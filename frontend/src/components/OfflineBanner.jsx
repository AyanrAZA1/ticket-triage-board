import { useEffect, useState } from 'react';

export default function OfflineBanner() {
  const [online, setOnline] = useState(navigator.onLine);
  const [serverReachable, setServerReachable] = useState(true);

  useEffect(() => {
    const goOnline = () => {
      setOnline(true);
      // The old failure says nothing about the new connection. The next request will tell.
      setServerReachable(true);
    };
    const goOffline = () => setOnline(false);
    const updateServer = (event) => setServerReachable(event.detail.reachable);

    window.addEventListener('online', goOnline);
    window.addEventListener('offline', goOffline);
    window.addEventListener('server-status', updateServer); // sent by api/tickets.js
    return () => {
      window.removeEventListener('online', goOnline);
      window.removeEventListener('offline', goOffline);
      window.removeEventListener('server-status', updateServer);
    };
  }, []);

  let message = '';
  if (!online) message = 'You are offline.';
  else if (!serverReachable) message = 'The ticket server cannot be reached.';

  return (
    <div role="status" aria-label="Connection">
      {message && (
        <p className="offline-banner">
          <strong>{message}</strong> Ticket data needs a connection. Anything still on screen may be out of date, and
          changes cannot be saved.
        </p>
      )}
    </div>
  );
}
