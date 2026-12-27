import { expect, test, vi } from 'vitest';
import { createTicket, exportUrl, listTickets } from '../api/tickets.js';
import { apiError, mockApi } from './helpers.jsx';

test('turns a 502 without JSON into a friendly error', async () => {
  mockApi(() => new Response('<html>Bad Gateway</html>', { status: 502 }));

  await expect(listTickets({})).rejects.toMatchObject({
    name: 'ApiError',
    status: 502,
    message: 'The ticket server cannot be reached. Check your connection and try again.',
  });
});

test('turns the empty 500 of the Vite proxy into the same error', async () => {
  mockApi(() => new Response('', { status: 500 }));
  await expect(listTickets({})).rejects.toThrow('cannot be reached');
});

test('turns a network failure into a friendly error', async () => {
  vi.stubGlobal('fetch', () => Promise.reject(new TypeError('Failed to fetch')));
  await expect(listTickets({})).rejects.toThrow('cannot be reached');
});

test('passes on the message and field errors of the server', async () => {
  const fieldErrors = [{ field: 'title', message: 'Title is required' }];
  mockApi(() => apiError(400, 'Validation failed', fieldErrors));

  await expect(createTicket({})).rejects.toMatchObject({ status: 400, message: 'Validation failed', fieldErrors });
});

test('leaves empty filters out of the export link and encodes the search', () => {
  expect(exportUrl({ status: '', priority: 'LOW', search: ' a&b ' })).toBe(
    '/api/tickets/export?priority=LOW&search=a%26b',
  );
  expect(exportUrl({ status: '', priority: '', search: ' ' })).toBe('/api/tickets/export');
});

test('keeps the filters in older browsers without URLSearchParams.size', () => {
  vi.spyOn(URLSearchParams.prototype, 'size', 'get').mockReturnValue(undefined);

  expect(exportUrl({ status: 'OPEN', priority: 'HIGH', search: '' })).toBe(
    '/api/tickets/export?status=OPEN&priority=HIGH',
  );
});
