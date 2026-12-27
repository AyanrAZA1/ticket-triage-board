import { screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { expect, test, vi } from 'vitest';
import { apiError, json, makeDetail, mockApi, openApp } from './helpers.jsx';

const updateForm = () => within(screen.getByRole('form', { name: 'Update ticket' }));
const commentForm = () => within(screen.getByRole('form', { name: 'Add a comment' }));

test('shows the ticket, its comments and its status history', async () => {
  mockApi(() =>
    json(
      makeDetail({
        status: 'IN_PROGRESS',
        comments: [{ id: 1, author: 'Ravi', body: 'Checking the mail logs.', createdAt: '2026-12-28T09:30:00Z' }],
        statusHistory: [
          { id: 1, oldStatus: 'OPEN', newStatus: 'IN_PROGRESS', actor: 'Meera', changedAt: '2026-12-28T10:00:00Z' },
        ],
      }),
    ),
  );
  openApp('/tickets/1');

  expect(screen.getByText('Loading ticket…')).toBeInTheDocument();
  expect(await screen.findByRole('heading', { level: 1, name: 'Cannot reset password' })).toBeInTheDocument();
  expect(screen.getByText('The reset email never arrives.')).toBeInTheDocument();
  expect(screen.getByRole('list', { name: 'Comments' })).toHaveTextContent('Checking the mail logs.');
  const history = screen.getByRole('region', { name: 'Status history' });
  expect(history).toHaveTextContent('Open to In progress');
  expect(history).toHaveTextContent('Meera');
});

test('explains empty comments and empty history', async () => {
  mockApi(() => json(makeDetail()));
  openApp('/tickets/1');

  expect(await screen.findByText(/No comments yet/)).toBeInTheDocument();
  expect(screen.getByText('The status has not changed yet.')).toBeInTheDocument();
});

test('sends only the changed fields with the name, and remembers the name', async () => {
  const requests = mockApi(({ method }) =>
    json(method === 'PATCH' ? makeDetail({ status: 'RESOLVED', assignee: null }) : makeDetail()),
  );
  openApp('/tickets/1');
  await screen.findByRole('form', { name: 'Update ticket' });

  await userEvent.selectOptions(updateForm().getByLabelText('Status'), 'Resolved');
  await userEvent.clear(updateForm().getByLabelText('Assignee'));
  await userEvent.type(updateForm().getByLabelText('Your name'), 'Asha');
  await userEvent.click(updateForm().getByRole('button', { name: 'Save changes' }));

  expect(await screen.findByText('Changes saved.')).toBeInTheDocument();
  expect(requests.at(-1)).toMatchObject({ method: 'PATCH', path: '/api/tickets/1' });
  expect(requests.at(-1).body).toEqual({ status: 'RESOLVED', assignee: '', actor: 'Asha' });
  expect(screen.getByText('Unassigned')).toBeInTheDocument();
  expect(commentForm().getByLabelText('Comment as')).toHaveValue('Asha');
  expect(localStorage.getItem('triage.yourName')).toBe('Asha');
});

test('does not send an update without changes', async () => {
  const requests = mockApi(() => json(makeDetail()));
  openApp('/tickets/1');

  await userEvent.click(await screen.findByRole('button', { name: 'Save changes' }));

  expect(await screen.findByText(/Nothing to save yet/)).toBeInTheDocument();
  expect(requests).toHaveLength(1);
});

test('keeps the choice and shows the reason when saving fails', async () => {
  mockApi(({ method }) => (method === 'PATCH' ? apiError(500, 'Could not save') : json(makeDetail())));
  openApp('/tickets/1');
  await screen.findByRole('form', { name: 'Update ticket' });

  await userEvent.selectOptions(updateForm().getByLabelText('Priority'), 'Low');
  await userEvent.click(updateForm().getByRole('button', { name: 'Save changes' }));

  expect(await screen.findByText('Could not save')).toBeInTheDocument();
  expect(updateForm().getByLabelText('Priority')).toHaveValue('LOW');
});

test('adds a comment and empties the box', async () => {
  localStorage.setItem('triage.yourName', 'Asha');
  const requests = mockApi(({ method }) =>
    method === 'POST'
      ? json({ id: 5, author: 'Asha', body: 'Fixed it.', createdAt: '2026-12-28T11:00:00Z' }, 201)
      : json(makeDetail()),
  );
  openApp('/tickets/1');
  await screen.findByRole('form', { name: 'Add a comment' });

  await userEvent.type(commentForm().getByLabelText('Comment'), 'Fixed it.');
  await userEvent.click(commentForm().getByRole('button', { name: 'Add comment' }));

  expect(await screen.findByText('Comment added.')).toBeInTheDocument();
  expect(screen.getByRole('list', { name: 'Comments' })).toHaveTextContent('Fixed it.');
  expect(commentForm().getByLabelText('Comment')).toHaveValue('');
  expect(requests.at(-1)).toMatchObject({
    method: 'POST',
    path: '/api/tickets/1/comments',
    body: { author: 'Asha', body: 'Fixed it.' },
  });
});

test('asks for name and text before it sends a comment', async () => {
  const requests = mockApi(() => json(makeDetail()));
  openApp('/tickets/1');

  await userEvent.click(await screen.findByRole('button', { name: 'Add comment' }));

  expect(screen.getByText('Enter your name.')).toBeInTheDocument();
  expect(screen.getByText('Write a comment first.')).toBeInTheDocument();
  expect(commentForm().getByLabelText('Comment as')).toHaveFocus();
  expect(requests).toHaveLength(1);
});

test('says so when the ticket does not exist', async () => {
  mockApi(() => apiError(404, 'Ticket 99 was not found'));
  openApp('/tickets/99');

  expect(await screen.findByRole('heading', { name: 'Ticket not found' })).toBeInTheDocument();
  expect(screen.getByRole('link', { name: 'Go to all tickets' })).toHaveAttribute('href', '/');
});

test('loads the ticket after Retry', async () => {
  let serverIsBroken = true;
  mockApi(() => (serverIsBroken ? apiError(500, 'Something went wrong') : json(makeDetail())));
  openApp('/tickets/1');
  await screen.findByText('Something went wrong');

  serverIsBroken = false;
  await userEvent.click(screen.getByRole('button', { name: 'Retry' }));

  expect(await screen.findByRole('heading', { name: 'Cannot reset password' })).toBeInTheDocument();
});

test('shows a not-found page for an unknown address', () => {
  openApp('/nowhere');
  expect(screen.getByRole('heading', { name: 'Page not found' })).toBeInTheDocument();
});

test('shows a comment once when an update brings it first, and keeps newly typed text', async () => {
  localStorage.setItem('triage.yourName', 'Asha');
  const comment = { id: 5, author: 'Asha', body: 'Fixed it.', createdAt: '2026-12-28T11:00:00Z' };
  let finishComment;
  mockApi(({ method }) => {
    if (method === 'POST') return new Promise((resolve) => { finishComment = () => resolve(json(comment, 201)); });
    return json(makeDetail(method === 'PATCH' ? { status: 'RESOLVED', comments: [comment] } : {}));
  });
  openApp('/tickets/1');
  await screen.findByRole('form', { name: 'Add a comment' });

  await userEvent.type(commentForm().getByLabelText('Comment'), 'Fixed it.');
  await userEvent.click(commentForm().getByRole('button', { name: 'Add comment' }));
  await userEvent.type(commentForm().getByLabelText('Comment'), ' One more thing');
  await userEvent.selectOptions(screen.getByLabelText('Status'), 'Resolved');
  await userEvent.click(screen.getByRole('button', { name: 'Save changes' }));
  await screen.findByText('Changes saved.');
  finishComment();

  expect(await screen.findByText('Comment added.')).toBeInTheDocument();
  expect(screen.getByRole('heading', { name: 'Comments (1)' })).toBeInTheDocument();
  expect(commentForm().getByLabelText('Comment')).toHaveValue('Fixed it. One more thing');
});

test('works when the browser blocks storage', async () => {
  vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => { throw new Error('blocked'); });
  vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => { throw new Error('blocked'); });
  mockApi(() => json(makeDetail()));
  openApp('/tickets/1');

  await userEvent.type(await screen.findByLabelText('Your name'), 'Asha');

  expect(screen.getByLabelText('Your name')).toHaveValue('Asha');
});

test('does not ask the API for an address that is not a ticket number', () => {
  const requests = mockApi(() => json({}));
  openApp('/tickets/export');

  expect(screen.getByRole('heading', { name: 'Ticket not found' })).toBeInTheDocument();
  expect(requests).toEqual([]);
});
