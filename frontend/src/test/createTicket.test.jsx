import { fireEvent, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test } from 'vitest';
import { apiError, json, makeDetail, mockApi, openApp, pageOf } from './helpers.jsx';

const title = () => screen.getByLabelText('Title');
const description = () => screen.getByLabelText('Description');
const submit = () => userEvent.click(screen.getByRole('button', { name: 'Create ticket' }));

test('asks for title and description before it sends anything', async () => {
  const requests = mockApi(() => json({}));
  openApp('/tickets/new');

  await userEvent.type(title(), '   ');
  await submit();

  expect(title()).toBeInvalid();
  expect(title()).toHaveAccessibleDescription(expect.stringContaining('Enter a title.'));
  expect(description()).toHaveAccessibleDescription(expect.stringContaining('Describe the problem.'));
  expect(title()).toHaveFocus();
  expect(requests).toHaveLength(0);
});

test('shows the server error beside its field and keeps the typed text', async () => {
  mockApi(() => apiError(400, 'Validation failed', [{ field: 'title', message: 'Title is not allowed' }]));
  openApp('/tickets/new');

  await userEvent.type(title(), 'Login fails');
  await userEvent.type(description(), 'Since this morning');
  await submit();

  expect(await screen.findByText('Title is not allowed')).toBeInTheDocument();
  expect(title()).toHaveAccessibleDescription(expect.stringContaining('Title is not allowed'));
  expect(title()).toHaveFocus();
  expect(title()).toHaveValue('Login fails');
  expect(description()).toHaveValue('Since this morning');
});

test('creates the ticket once and opens it', async () => {
  const created = makeDetail({ id: 7, title: 'Login fails', priority: 'URGENT' });
  const requests = mockApi(({ method }) => json(created, method === 'POST' ? 201 : 200));
  openApp('/tickets/new');

  await userEvent.type(title(), ' Login fails ');
  await userEvent.type(description(), 'Since this morning');
  await userEvent.selectOptions(screen.getByLabelText('Priority'), 'Urgent');
  const form = screen.getByRole('form', { name: 'New ticket' });
  fireEvent.submit(form);
  fireEvent.submit(form);

  expect(await screen.findByRole('heading', { level: 1, name: 'Login fails' })).toBeInTheDocument();
  expect(screen.getByTestId('url')).toHaveTextContent('/tickets/7');
  const posts = requests.filter((request) => request.method === 'POST');
  expect(posts).toHaveLength(1);
  expect(posts[0].body).toEqual({
    title: 'Login fails',
    description: 'Since this morning',
    priority: 'URGENT',
    assignee: '',
  });
});

test('does not pull the user back who left while the ticket was being saved', async () => {
  let finishSaving;
  mockApi(({ method }) =>
    method === 'POST'
      ? new Promise((resolve) => { finishSaving = () => resolve(json(makeDetail({ id: 7 }), 201)); })
      : pageOf([]),
  );
  openApp('/tickets/new');
  await userEvent.type(title(), 'Login fails');
  await userEvent.type(description(), 'Since this morning');
  await submit();

  await userEvent.click(screen.getByRole('link', { name: 'All tickets' }));
  await screen.findByRole('heading', { name: 'No tickets yet' });
  finishSaving();
  await new Promise((resolve) => setTimeout(resolve, 20));

  expect(screen.getByTestId('url')).toHaveTextContent(/^\/$/);
});
