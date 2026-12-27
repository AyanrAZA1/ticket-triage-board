import { act, fireEvent, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test, vi } from 'vitest';
import { apiError, json, makeDetail, makeTicket, mockApi, openApp, pageOf } from './helpers.jsx';

const url = () => screen.getByTestId('url').textContent;

test('shows a loading message, then the tickets and their count', async () => {
  mockApi(() => pageOf([makeTicket(), makeTicket({ id: 2, title: 'Printer offline', assignee: null })]));
  openApp();

  expect(screen.getByText('Loading tickets…')).toBeInTheDocument();
  expect(await screen.findByText('2 tickets')).toBeInTheDocument();

  const [first, second] = within(screen.getByRole('list', { name: 'Tickets' })).getAllByRole('listitem');
  expect(first).toHaveTextContent('Cannot reset password');
  expect(first).toHaveTextContent('Priority: High');
  expect(first).toHaveTextContent('Status: Open');
  expect(within(second).getByRole('link', { name: 'Printer offline' })).toHaveAttribute('href', '/tickets/2');
  expect(second).toHaveTextContent('Unassigned');
});

test('invites to create a ticket when the database is empty', async () => {
  mockApi(() => pageOf([]));
  openApp();

  expect(await screen.findByRole('heading', { name: 'No tickets yet' })).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Create a ticket' })).toHaveAttribute('href', '/tickets/new');
});

test('offers to clear the filters when nothing matches them', async () => {
  mockApi(({ query }) => pageOf(query.status ? [] : [makeTicket()]));
  openApp('/?status=CLOSED');

  expect(await screen.findByRole('heading', { name: 'No tickets match these filters' })).toBeInTheDocument();
  await userEvent.click(screen.getByRole('button', { name: 'Clear all filters' }));

  expect(await screen.findByText('Cannot reset password')).toBeInTheDocument();
  expect(url()).toBe('/');
});

test('shows an error and loads the tickets after Retry', async () => {
  let serverIsBroken = true;
  mockApi(() => (serverIsBroken ? apiError(500, 'Something went wrong') : pageOf([makeTicket()])));
  openApp();

  expect(await screen.findByRole('heading', { name: 'Tickets could not be loaded' })).toBeInTheDocument();
  expect(screen.getByText('Something went wrong')).toBeInTheDocument();

  serverIsBroken = false;
  await userEvent.click(screen.getByRole('button', { name: 'Retry' }));

  expect(await screen.findByText('Cannot reset password')).toBeInTheDocument();
  expect(screen.queryByText('Something went wrong')).not.toBeInTheDocument();
});

test('sends status and priority together and shows only the result', async () => {
  const tickets = [
    makeTicket({ id: 1, title: 'Open and high' }),
    makeTicket({ id: 2, title: 'Open and low', priority: 'LOW' }),
    makeTicket({ id: 3, title: 'Closed and high', status: 'CLOSED' }),
  ];
  const requests = mockApi(({ query }) =>
    pageOf(
      tickets.filter(
        (ticket) =>
          (!query.status || ticket.status === query.status) && (!query.priority || ticket.priority === query.priority),
      ),
    ),
  );
  openApp();
  await screen.findByText('3 tickets');

  await userEvent.selectOptions(screen.getByLabelText('Status'), 'Open');
  await userEvent.selectOptions(screen.getByLabelText('Priority'), 'High');

  expect(await screen.findByText('1 ticket')).toBeInTheDocument();
  expect(screen.getByText('Open and high')).toBeInTheDocument();
  expect(screen.queryByText('Open and low')).not.toBeInTheDocument();
  expect(screen.queryByText('Closed and high')).not.toBeInTheDocument();
  expect(requests.at(-1).query).toEqual({ status: 'OPEN', priority: 'HIGH', page: '0', size: '10' });
  expect(url()).toBe('/?status=OPEN&priority=HIGH');
  expect(screen.getByRole('link', { name: 'Export CSV' })).toHaveAttribute(
    'href',
    '/api/tickets/export?status=OPEN&priority=HIGH',
  );
});

test('reads the filters from the URL, so a refresh keeps them', async () => {
  const requests = mockApi(() => pageOf([makeTicket()], { page: 1, totalElements: 11, totalPages: 2 }));
  openApp('/?status=OPEN&search=reset&page=2');

  expect(await screen.findByText('Page 2 of 2')).toBeInTheDocument();
  expect(screen.getByLabelText('Status')).toHaveValue('OPEN');
  expect(screen.getByLabelText('Search')).toHaveValue('reset');
  expect(requests[0].query).toEqual({ status: 'OPEN', search: 'reset', page: '1', size: '10' });
});

test('waits for a pause in typing before it searches', async () => {
  const requests = mockApi(() => pageOf([makeTicket()]));
  openApp();
  await screen.findByText('1 ticket');

  // Fake time: on a busy computer real key presses can be more than 300 ms apart.
  vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
  for (const text of ['r', 're', 'res', 'rese', 'reset']) {
    fireEvent.change(screen.getByLabelText('Search'), { target: { value: text } });
    await act(async () => vi.advanceTimersByTime(299));
  }
  expect(requests).toHaveLength(1);

  await act(async () => vi.advanceTimersByTime(1));
  expect(requests.map((request) => request.query.search)).toEqual([undefined, 'reset']);
  expect(url()).toBe('/?search=reset');
});

test('keeps the typed search when a filter changes before the pause is over', async () => {
  const requests = mockApi(() => pageOf([makeTicket()]));
  openApp();
  await screen.findByText('1 ticket');

  await userEvent.type(screen.getByLabelText('Search'), 'reset');
  await userEvent.selectOptions(screen.getByLabelText('Status'), 'Open');

  await waitFor(() => expect(requests.at(-1).query).toMatchObject({ status: 'OPEN', search: 'reset' }));
});

test('changes page, and goes back to page 1 when a filter changes', async () => {
  const requests = mockApi(({ query }) =>
    pageOf([makeTicket()], { page: Number(query.page), totalElements: 25, totalPages: 3 }),
  );
  openApp();
  await screen.findByText('Page 1 of 3');

  await userEvent.click(screen.getByRole('button', { name: 'Next' }));
  expect(await screen.findByText('Page 2 of 3')).toBeInTheDocument();

  await userEvent.selectOptions(screen.getByLabelText('Priority'), 'Urgent');
  expect(await screen.findByText('Page 1 of 3')).toBeInTheDocument();
  expect(requests.at(-1).query).toMatchObject({ priority: 'URGENT', page: '0' });
});

test('opens the last page when the page in the URL does not exist', async () => {
  mockApi(({ query }) =>
    pageOf(query.page === '1' ? [makeTicket()] : [], { page: Number(query.page), totalElements: 11, totalPages: 2 }),
  );
  openApp('/?page=9');

  expect(await screen.findByText('Page 2 of 2')).toBeInTheDocument();
  expect(url()).toBe('/?page=2');
});

test('clears every filter at once', async () => {
  const requests = mockApi(() => pageOf([makeTicket()]));
  openApp('/?status=OPEN&priority=HIGH&search=reset');
  await screen.findByText('1 ticket');

  await userEvent.click(screen.getByRole('button', { name: 'Clear filters' }));

  await waitFor(() => expect(requests.at(-1).query).toEqual({ page: '0', size: '10' }));
  expect(await screen.findByText('1 ticket')).toBeInTheDocument();
  expect(screen.getByLabelText('Search')).toHaveValue('');
  expect(screen.getByLabelText('Status')).toHaveValue('');
  expect(url()).toBe('/');
});

test('ignores a slow answer that arrives after a newer one', async () => {
  let sendSlowAnswer;
  mockApi(({ query }) => {
    if (query.status === 'CLOSED') return pageOf([makeTicket({ title: 'Newer answer' })]);
    return new Promise((resolve) => {
      sendSlowAnswer = () => resolve(pageOf([makeTicket({ title: 'Older answer' })]));
    });
  });
  openApp();

  await userEvent.selectOptions(screen.getByLabelText('Status'), 'Closed');
  expect(await screen.findByText('Newer answer')).toBeInTheDocument();

  sendSlowAnswer();
  await new Promise((resolve) => setTimeout(resolve, 20));

  expect(screen.getByText('Newer answer')).toBeInTheDocument();
  expect(screen.queryByText('Older answer')).not.toBeInTheDocument();
});

test('the search box follows the Back button', async () => {
  mockApi(() => pageOf([makeTicket()]));
  openApp('/?search=reset');
  await screen.findByText('1 ticket');
  await userEvent.click(screen.getByRole('button', { name: 'Clear filters' }));
  await waitFor(() => expect(url()).toBe('/'));

  await userEvent.click(screen.getByRole('button', { name: 'Test: browser Back' }));

  await waitFor(() => expect(screen.getByLabelText('Search')).toHaveValue('reset'));
  expect(url()).toBe('/?search=reset');
});

test('keeps keyboard focus on the last page and after clearing the filters', async () => {
  const requests = mockApi(({ query }) =>
    pageOf([makeTicket()], { page: Number(query.page), totalElements: 11, totalPages: 2 }),
  );
  openApp('/?status=OPEN');
  await screen.findByText('Page 1 of 2');

  const next = screen.getByRole('button', { name: 'Next' });
  await userEvent.click(next);
  await screen.findByText('Page 2 of 2');
  expect(next).toHaveFocus();
  expect(next).toHaveAttribute('aria-disabled', 'true');

  const sent = requests.length;
  await userEvent.click(next);
  expect(requests).toHaveLength(sent);

  await userEvent.click(screen.getByRole('button', { name: 'Clear filters' }));
  expect(screen.getByLabelText('Search')).toHaveFocus();
});

test('moves focus to the new page when a ticket is opened', async () => {
  mockApi(({ path }) => (path === '/api/tickets' ? pageOf([makeTicket()]) : json(makeDetail())));
  openApp();

  await userEvent.click(await screen.findByRole('link', { name: 'Cannot reset password' }));

  expect(await screen.findByRole('heading', { level: 1, name: 'Cannot reset password' })).toBeInTheDocument();
  expect(screen.getByRole('main')).toHaveFocus();
});
