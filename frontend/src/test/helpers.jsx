import { render } from '@testing-library/react';
import { MemoryRouter, useLocation } from 'react-router-dom';
import { vi } from 'vitest';
import App from '../App.jsx';

export function json(body, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

export function apiError(status, message, fieldErrors = []) {
  return json({ status, message, fieldErrors }, status);
}

// Replaces the network. "answer" gets every request and returns the response.
// The returned list shows what the app really sent.
export function mockApi(answer) {
  const requests = [];
  vi.stubGlobal('fetch', async (address, options = {}) => {
    const url = new URL(address, 'http://localhost');
    const request = {
      method: options.method ?? 'GET',
      path: url.pathname,
      query: Object.fromEntries(url.searchParams),
      body: options.body ? JSON.parse(options.body) : undefined,
    };
    requests.push(request);
    return answer(request);
  });
  return requests;
}

// Makes the URL visible to the tests.
function CurrentUrl() {
  const { pathname, search } = useLocation();
  return <output data-testid="url">{pathname + search}</output>;
}

export function openApp(url = '/') {
  return render(
    <MemoryRouter initialEntries={[url]}>
      <App />
      <CurrentUrl />
    </MemoryRouter>,
  );
}

export function makeTicket(changes = {}) {
  return {
    id: 1,
    title: 'Cannot reset password',
    status: 'OPEN',
    priority: 'HIGH',
    assignee: 'Meera',
    createdAt: '2026-12-28T09:00:00Z',
    updatedAt: '2026-12-28T09:00:00Z',
    ...changes,
  };
}

export function makeDetail(changes = {}) {
  return makeTicket({ description: 'The reset email never arrives.', comments: [], statusHistory: [], ...changes });
}

export function pageOf(tickets, { page = 0, totalElements = tickets.length, totalPages = tickets.length ? 1 : 0 } = {}) {
  return json({ content: tickets, page, size: 10, totalElements, totalPages });
}
