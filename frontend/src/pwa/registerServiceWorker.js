// Production only: in development a cached file would hide the latest code change.
export function registerServiceWorker() {
  if (!import.meta.env.PROD || !('serviceWorker' in navigator)) return;

  // Waiting for "load" keeps the first visit fast.
  window.addEventListener('load', () => {
    // updateViaCache "none": always check the server for a new sw.js.
    navigator.serviceWorker.register('/sw.js', { updateViaCache: 'none' }).catch((error) => {
      // The app works without it, only the offline page is missing.
      console.warn('Service worker was not registered', error);
    });
  });
}
