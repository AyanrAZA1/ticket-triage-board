import { useEffect, useRef } from 'react';
import { Link, NavLink, Route, Routes, useLocation } from 'react-router-dom';
import InstallButton from './components/InstallButton.jsx';
import OfflineBanner from './components/OfflineBanner.jsx';
import StateMessage from './components/StateMessage.jsx';
import CreateTicketPage from './pages/CreateTicketPage.jsx';
import TicketDetailPage from './pages/TicketDetailPage.jsx';
import TicketListPage from './pages/TicketListPage.jsx';
import { usePageTitle } from './usePageTitle.js';

export default function App() {
  const { pathname } = useLocation();
  const mainRef = useRef(null);
  const shownPath = useRef(pathname);

  // The browser does not move focus on a client-side page change. Without this,
  // keyboard and screen reader users would stay on the link they just left.
  useEffect(() => {
    if (shownPath.current === pathname) return;
    shownPath.current = pathname;
    mainRef.current.focus({ preventScroll: true });
    window.scrollTo(0, 0);
  }, [pathname]);

  return (
    <>
      <a className="skip-link" href="#main">Skip to content</a>
      <header className="site-header">
        <div className="site-header__inner">
          <Link className="brand" to="/">
            <img src="/favicon.svg" alt="" width="36" height="36" />
            Triage Board
          </Link>
          <nav aria-label="Main">
            <NavLink to="/" end>Tickets</NavLink>
          </nav>
          <InstallButton />
        </div>
      </header>
      <OfflineBanner />
      <main id="main" ref={mainRef} tabIndex={-1}>
        <Routes>
          <Route path="/" element={<TicketListPage />} />
          <Route path="/tickets/new" element={<CreateTicketPage />} />
          <Route path="/tickets/:id" element={<TicketDetailPage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </main>
    </>
  );
}

function NotFoundPage() {
  usePageTitle('Page not found');
  return (
    <StateMessage title="Page not found" heading="h1" text="This address does not match any page.">
      <Link className="button" to="/">Go to all tickets</Link>
    </StateMessage>
  );
}
