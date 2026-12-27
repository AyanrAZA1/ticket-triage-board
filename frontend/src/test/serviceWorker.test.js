import { readFileSync } from 'node:fs';
import { beforeEach, expect, test, vi } from 'vitest';

const ORIGIN = 'http://localhost:5180';
const code = readFileSync('public/sw.js', 'utf8');

// Runs the real sw.js with a small stand-in for the browser's cache and network.
let handlers;
let saved; // path -> response
let network; // path -> response text, or missing when offline
let deletedCaches;
let htmlInstead; // a path that is answered with the app page

const pathOf = (request) => new URL(request.url ?? request, ORIGIN).pathname;

beforeEach(() => {
  handlers = {};
  saved = new Map();
  network = {};
  deletedCaches = [];
  htmlInstead = undefined;

  const fetch = vi.fn(async (request) => {
    const path = pathOf(request);
    if (path === htmlInstead) return new Response('<html>', { headers: { 'Content-Type': 'text/html' } });
    if (!(path in network)) throw new TypeError('Failed to fetch');
    const type = path.includes('.') ? 'text/plain' : 'text/html';
    return new Response(network[path], { headers: { 'Content-Type': type } });
  });
  // Like a real browser with Vite's "Vary: Origin": no match unless Vary is ignored.
  const match = async (request, options) => (options?.ignoreVary ? saved.get(pathOf(request))?.clone() : undefined);
  const cache = {
    match,
    put: async (path, response) => saved.set(path, response),
    keys: async () => [...saved.keys()].map((path) => ({ url: ORIGIN + path })),
    delete: async (request) => saved.delete(pathOf(request)),
  };
  const caches = {
    open: async () => cache,
    match,
    keys: async () => ['triage-shell-v0', 'triage-shell-v1'],
    delete: async (name) => deletedCaches.push(name),
  };
  const self = {
    location: new URL(ORIGIN),
    addEventListener: (type, handler) => { handlers[type] = handler; },
    skipWaiting: () => {},
    clients: { claim: async () => {} },
  };
  new Function('self', 'caches', 'fetch', code)(self, caches, fetch);
});

// Sends an event to the worker and waits until all its work is done.
async function send(type, request) {
  const work = [];
  let answer;
  handlers[type]({
    request,
    waitUntil: (promise) => work.push(promise),
    respondWith: (promise) => { answer = promise; },
  });
  const response = await answer;
  await Promise.all(work);
  return response;
}

const get = (path, mode = 'cors', method = 'GET') => ({ url: ORIGIN + path, mode, method });

test.each([
  ['the list', get('/api/tickets?status=OPEN')],
  ['one ticket', get('/api/tickets/1')],
  ['a new comment', get('/api/tickets/1/comments', 'cors', 'POST')],
  ['the CSV export, opened as a page', get('/api/tickets/export', 'navigate')],
])('never handles the API: %s', (name, request) => {
  const respondWith = vi.fn();
  const waitUntil = vi.fn();
  handlers.fetch({ request, respondWith, waitUntil });

  expect(respondWith).not.toHaveBeenCalled();
  expect(waitUntil).not.toHaveBeenCalled();
});

test('saves the page and its hashed files on install, then works offline', async () => {
  network = {
    '/': '<link href="/assets/a1.css"><script src="/assets/a1.js"></script>',
    '/assets/a1.css': 'css one',
    '/assets/a1.js': 'js one',
  };
  await send('install');
  expect([...saved.keys()]).toEqual(['/assets/a1.css', '/assets/a1.js', '/']);

  network = {}; // offline
  const page = await send('fetch', get('/tickets/5', 'navigate'));
  expect(await page.text()).toContain('/assets/a1.js');
  const script = await send('fetch', get('/assets/a1.js'));
  expect(await script.text()).toBe('js one');
});

test('shows a new build at once and replaces the saved files', async () => {
  network = { '/': '<script src="/assets/old.js"></script>', '/assets/old.js': 'old' };
  await send('install');

  network = { '/': '<script src="/assets/new.js"></script>', '/assets/new.js': 'new' };
  const page = await send('fetch', get('/', 'navigate'));

  expect(await page.text()).toContain('/assets/new.js');
  expect([...saved.keys()].sort()).toEqual(['/', '/assets/new.js']);
});

test('deletes caches of older versions when it starts', async () => {
  await send('activate');
  expect(deletedCaches).toEqual(['triage-shell-v0']);
});

test('refuses to save the app page in place of a missing script', async () => {
  network = { '/': '<script src="/assets/gone.js"></script>' };
  // Like many servers: a missing file is answered with the page and status 200.
  htmlInstead = '/assets/gone.js';

  await expect(send('install')).rejects.toThrow('/assets/gone.js could not be loaded');
  expect([...saved.keys()]).toEqual([]);
});
