// Service worker: keeps the app itself (HTML, JS, CSS, icons) available offline.
// Ticket data is never cached, so nobody can mistake an old ticket for a current one.

const CACHE = 'triage-shell-v1';
const PAGE = '/';

// Vite answers with "Vary: Origin", and the browser adds an Origin header to module
// scripts. Without this option the saved copy would not count as a match offline.
const MATCH = { ignoreVary: true };

// Vite puts a hash in every /assets file name, so a list written here would be
// wrong after the next build. The built page already names the files it needs.
function findShellFiles(html) {
  const links = html.matchAll(/(?:src|href)="(\/[^"]+)"/g);
  return [...new Set([...links].map((match) => match[1]))];
}

// Many servers answer a missing file with the app page and status 200. Saved as a
// script, that page would keep the app blank, so it counts as a failure here.
async function loadFile(file) {
  const response = await fetch(file);
  const isPage = response.headers.get('content-type')?.includes('text/html');
  if (!response.ok || isPage) throw new Error(`${file} could not be loaded`);
  return response;
}

// Saves one version of the app: its files first and the page last, so the saved
// page never points to a file that is missing. Then removes the previous version's files.
async function saveShell(response) {
  const html = await response.clone().text();
  const files = findShellFiles(html);
  const cache = await caches.open(CACHE);

  for (const file of files) {
    if (!(await cache.match(file, MATCH))) await cache.put(file, await loadFile(file));
  }
  await cache.put(PAGE, response);

  for (const request of await cache.keys()) {
    const { pathname } = new URL(request.url);
    if (pathname.startsWith('/assets/') && !files.includes(pathname)) await cache.delete(request, MATCH);
  }
}

self.addEventListener('install', (event) => {
  // "reload" skips the browser's HTTP cache, so an old page is not saved as the new one.
  event.waitUntil(
    fetch(PAGE, { cache: 'reload' }).then((response) => {
      if (!response.ok) throw new Error('The app page could not be loaded');
      return saveShell(response);
    }),
  );
  // Safe to take over at once: a new build has new file names, so versions cannot mix.
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((names) => Promise.all(names.filter((name) => name !== CACHE).map((name) => caches.delete(name))))
      .then(() => self.clients.claim()),
  );
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  const url = new URL(request.url);

  if (request.method !== 'GET' || url.origin !== self.location.origin) return;
  // No respondWith() means the browser handles the request as if there were no service worker.
  if (url.pathname === '/api' || url.pathname.startsWith('/api/')) return;

  if (request.mode === 'navigate') {
    event.respondWith(openPage(event));
  } else if (url.pathname.startsWith('/assets/')) {
    event.respondWith(cacheFirst(request));
  } else {
    event.respondWith(networkFirst(request));
  }
});

// Network first, so an online user always gets the newest build.
async function openPage(event) {
  try {
    const response = await fetch(event.request);
    // An icon opened in its own tab is a navigation too, but it is not the app page.
    const isPage = response.headers.get('content-type')?.includes('text/html');
    if (response.ok && isPage) {
      // Keeps the offline copy up to date. A failed save must not break the page.
      event.waitUntil(saveShell(response.clone()).catch(() => {}));
    }
    return response;
  } catch {
    // Every route is the same single-page app, so one saved page serves them all.
    return (await caches.match(PAGE, MATCH)) || Response.error();
  }
}

// A hashed file never changes, so a saved copy is always right.
async function cacheFirst(request) {
  return (await caches.match(request, MATCH)) || fetch(request);
}

// Icons and the manifest keep their names between builds, so ask the network first.
async function networkFirst(request) {
  try {
    return await fetch(request);
  } catch {
    return (await caches.match(request, MATCH)) || Response.error();
  }
}
