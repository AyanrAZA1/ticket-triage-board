import { useEffect, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { listTickets } from '../api/tickets.js';
import Pagination from '../components/Pagination.jsx';
import StateMessage from '../components/StateMessage.jsx';
import TicketFilters from '../components/TicketFilters.jsx';
import TicketList from '../components/TicketList.jsx';
import { PAGE_SIZE, PRIORITIES, STATUSES } from '../constants.js';
import { usePageTitle } from '../usePageTitle.js';

const SEARCH_DELAY_MS = 300;

// The URL can be typed by hand, so unknown values fall back to "no filter" and page 1.
function readFilters(params) {
  const known = (options, value) => (options.some((option) => option.value === value) ? value : '');
  const page = params.get('page') ?? '';
  return {
    status: known(STATUSES, params.get('status')),
    priority: known(PRIORITIES, params.get('priority')),
    search: params.get('search') ?? '',
    page: /^[1-9]\d{0,5}$/.test(page) ? Number(page) : 1,
  };
}

export default function TicketListPage() {
  usePageTitle('Tickets');
  // The URL is the only place where filters live. That is why refresh and Back just work.
  const [params, setParams] = useSearchParams();
  const filters = readFilters(params);
  const { status, priority, search, page } = filters;
  const hasFilters = Boolean(status || priority || search.trim());

  const [searchText, setSearchText] = useState(search);
  const lastSearch = useRef(search);
  const searchRef = useRef(null);

  // The newest filters asked for. React may show a new URL a moment later, and a second
  // change in that moment must build on the first one, not on the old URL.
  const wanted = useRef({});
  useEffect(() => {
    wanted.current = { status, priority, search };
  }, [status, priority, search]);

  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);
  const [loading, setLoading] = useState(true);
  const [reloadCount, setReloadCount] = useState(0);
  const reload = () => setReloadCount((count) => count + 1);

  function changeFilters(changes, options) {
    const next = { ...wanted.current, ...changes };
    wanted.current = next;
    // "page" is left out on purpose: a new filter always starts at page 1.
    setParams(Object.fromEntries(Object.entries(next).filter(([, value]) => value)), options);
  }

  function changePage(newPage, options) {
    const next = new URLSearchParams(params);
    next.set('page', newPage);
    setParams(next, options);
  }

  function clearFilters() {
    setSearchText('');
    changeFilters({ status: '', priority: '', search: '' });
    // The clicked button disappears now, so keyboard focus needs a new place.
    searchRef.current.focus();
  }

  // Search box to URL, after a short pause in typing.
  useEffect(() => {
    const newSearch = searchText.trim() ? searchText : '';
    if (newSearch === search) return undefined;
    const timer = setTimeout(() => {
      lastSearch.current = newSearch;
      // "replace" keeps half-typed words out of the browser history.
      changeFilters({ search: newSearch }, { replace: true });
    }, SEARCH_DELAY_MS);
    return () => clearTimeout(timer);
  }, [searchText, params]);

  // URL to search box, only when the URL changed some other way, such as Back.
  useEffect(() => {
    if (search === lastSearch.current) return;
    lastSearch.current = search;
    setSearchText(search);
  }, [search]);

  useEffect(() => {
    const controller = new AbortController();

    async function load() {
      setLoading(true);
      setError(null);
      try {
        const query = { status, priority, search, page: page - 1, size: PAGE_SIZE }; // the API counts from 0
        const data = await listTickets(query, controller.signal);
        // A newer request has started, so this answer is old news.
        if (controller.signal.aborted) return;
        if (data.totalPages > 0 && page > data.totalPages) {
          changePage(data.totalPages, { replace: true });
          return;
        }
        setResult(data);
        setLoading(false);
      } catch (failure) {
        if (controller.signal.aborted) return;
        // Old rows must not stay on screen as if they were the answer.
        setResult(null);
        setError(failure);
        setLoading(false);
      }
    }

    load();
    return () => controller.abort();
  }, [status, priority, search, page, reloadCount]);

  // Back online: replace what may have gone out of date in the meantime.
  useEffect(() => {
    window.addEventListener('online', reload);
    return () => window.removeEventListener('online', reload);
  }, []);

  const total = result?.totalElements ?? 0;
  let summary = `${total} ${total === 1 ? 'ticket' : 'tickets'}`;
  if (loading) summary = 'Loading tickets…';
  else if (error) summary = '';

  return (
    <>
      <div className="page-head">
        <h1>Tickets</h1>
        <Link className="button" to="/tickets/new">New ticket</Link>
      </div>

      <TicketFilters
        filters={filters}
        searchText={searchText}
        hasFilters={hasFilters}
        searchRef={searchRef}
        onSearchText={setSearchText}
        onFilter={changeFilters}
        onClear={clearFilters}
      />

      <p className="summary" role="status" aria-label="Result count">{summary}</p>

      {error && (
        <StateMessage kind="error" title="Tickets could not be loaded" text={error.message}>
          <button type="button" className="button" onClick={reload}>Retry</button>
        </StateMessage>
      )}

      {result && (
        <div className={loading ? 'results is-loading' : 'results'} aria-busy={loading}>
          {total > 0 && (
            <>
              <TicketList tickets={result.content} />
              <Pagination page={result.page + 1} totalPages={result.totalPages} onPage={changePage} />
            </>
          )}
          {total === 0 && !loading && hasFilters && (
            <StateMessage title="No tickets match these filters" text="Try another word, or remove a filter.">
              <button type="button" className="button" onClick={clearFilters}>Clear all filters</button>
            </StateMessage>
          )}
          {total === 0 && !loading && !hasFilters && (
            <StateMessage title="No tickets yet" text="Create the first one to start the board.">
              <Link className="button" to="/tickets/new">Create a ticket</Link>
            </StateMessage>
          )}
        </div>
      )}
    </>
  );
}
