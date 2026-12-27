export class ApiError extends Error {
  constructor(message, status = 0, fieldErrors = []) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

const UNREACHABLE = 'The ticket server cannot be reached. Check your connection and try again.';

// OfflineBanner listens to this event, so pages do not have to pass the news around.
function reportServer(reachable) {
  window.dispatchEvent(new CustomEvent('server-status', { detail: { reachable } }));
}

async function request(path, { method = 'GET', body, signal } = {}) {
  let response;
  let data = null;
  try {
    response = await fetch(`/api/tickets${path}`, {
      method,
      signal,
      headers: body ? { 'Content-Type': 'application/json' } : undefined,
      body: body ? JSON.stringify(body) : undefined,
    });
    const text = await response.text();
    data = parseJson(text);
  } catch (error) {
    // An aborted request is our own choice, not a connection problem.
    if (error.name === 'AbortError') throw error;
    reportServer(false);
    throw new ApiError(UNREACHABLE);
  }

  // Our API always answers in JSON. A 5xx without JSON comes from the proxy
  // in front of it, which means the API itself is down.
  if (!data && response.status >= 500) {
    reportServer(false);
    throw new ApiError(UNREACHABLE, response.status);
  }
  reportServer(true);

  if (!data) throw new ApiError('The server sent an answer this app does not understand. Try again.', response.status);
  if (!response.ok) {
    throw new ApiError(data.message || 'Something went wrong. Try again.', response.status, data.fieldErrors ?? []);
  }
  return data;
}

function parseJson(text) {
  try {
    return JSON.parse(text);
  } catch {
    return null;
  }
}

// Leaves out empty filters, so the list and the CSV export always use the same rules.
function toQuery(params) {
  const query = new URLSearchParams();
  for (const [key, value] of Object.entries(params)) {
    const text = String(value ?? '').trim();
    if (text) query.set(key, text);
  }
  const result = query.toString();
  return result ? `?${result}` : '';
}

export function listTickets({ status, priority, search, page, size }, signal) {
  return request(toQuery({ status, priority, search, page, size }), { signal });
}

export function exportUrl({ status, priority, search }) {
  return `/api/tickets/export${toQuery({ status, priority, search })}`;
}

export function getTicket(id, signal) {
  return request(`/${id}`, { signal });
}

export function createTicket(ticket) {
  return request('', { method: 'POST', body: ticket });
}

export function updateTicket(id, changes) {
  return request(`/${id}`, { method: 'PATCH', body: changes });
}

export function addComment(id, comment) {
  return request(`/${id}/comments`, { method: 'POST', body: comment });
}
