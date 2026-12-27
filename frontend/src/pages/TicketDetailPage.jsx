import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getTicket } from '../api/tickets.js';
import { PriorityBadge, StatusBadge } from '../components/Badge.jsx';
import CommentForm from '../components/CommentForm.jsx';
import CommentList from '../components/CommentList.jsx';
import StateMessage from '../components/StateMessage.jsx';
import StatusHistory from '../components/StatusHistory.jsx';
import UpdateTicketForm from '../components/UpdateTicketForm.jsx';
import { formatDate } from '../formatDate.js';
import { usePageTitle } from '../usePageTitle.js';
import { useStoredName } from '../useStoredName.js';

// The key gives every ticket its own fresh page: no text or error from the last one stays.
export default function TicketDetailPage() {
  const { id } = useParams();
  return <TicketDetail key={id} id={id} />;
}

function TicketDetail({ id }) {
  const [ticket, setTicket] = useState(null);
  const [error, setError] = useState(null);
  const [reloadCount, setReloadCount] = useState(0);
  const [name, setName] = useStoredName();
  const isNumber = /^\d+$/.test(id);
  const reload = () => setReloadCount((count) => count + 1);

  useEffect(() => {
    if (!isNumber) return undefined; // for example /tickets/export: do not ask the API
    const controller = new AbortController();

    async function load() {
      setError(null);
      try {
        const data = await getTicket(id, controller.signal);
        if (!controller.signal.aborted) setTicket(data);
      } catch (failure) {
        if (!controller.signal.aborted) setError(failure);
      }
    }

    load();
    return () => controller.abort();
  }, [id, reloadCount]);

  useEffect(() => {
    window.addEventListener('online', reload);
    return () => window.removeEventListener('online', reload);
  }, []);

  function showNewComment(comment) {
    setTicket((previous) => {
      // An update that was saved at the same moment may have brought this comment already.
      if (previous.comments.some(({ id: known }) => known === comment.id)) return previous;
      return { ...previous, updatedAt: comment.createdAt, comments: [...previous.comments, comment] };
    });
  }

  // The API answers 400 when the number is far too big. For the user that is also "no such ticket".
  const notFound = !isNumber || error?.status === 404 || error?.status === 400;
  usePageTitle(notFound ? 'Ticket not found' : ticket ? `#${ticket.id} ${ticket.title}` : 'Ticket');

  if (notFound) {
    return (
      <StateMessage title="Ticket not found" heading="h1" text={`There is no ticket with the number "${id}".`}>
        <Link className="button" to="/">Go to all tickets</Link>
      </StateMessage>
    );
  }

  if (!ticket && error) {
    return (
      <StateMessage kind="error" heading="h1" title="The ticket could not be loaded" text={error.message}>
        <button type="button" className="button" onClick={reload}>Retry</button>
        <Link className="button button--quiet" to="/">Go to all tickets</Link>
      </StateMessage>
    );
  }

  if (!ticket) return <p className="summary" role="status">Loading ticket…</p>;

  return (
    <>
      <Link className="back-link" to="/">All tickets</Link>

      {/* Refreshing failed, but a half-written comment must not disappear. */}
      {error && (
        <div className="feedback feedback--error" role="alert">
          <p>This ticket may be out of date. {error.message}</p>
          <button type="button" className="button button--quiet" onClick={reload}>Refresh</button>
        </div>
      )}

      <header className="ticket-head">
        <span className={`stub stub--${ticket.priority}`}>#{ticket.id}</span>
        <div className="ticket-head__body">
          <h1>{ticket.title}</h1>
          <dl className="facts">
            <div><dt>Status</dt><dd><StatusBadge value={ticket.status} /></dd></div>
            <div><dt>Priority</dt><dd><PriorityBadge value={ticket.priority} /></dd></div>
            <div><dt>Assignee</dt><dd>{ticket.assignee || <span className="muted">Unassigned</span>}</dd></div>
            <div><dt>Created</dt><dd><time dateTime={ticket.createdAt}>{formatDate(ticket.createdAt)}</time></dd></div>
            <div><dt>Updated</dt><dd><time dateTime={ticket.updatedAt}>{formatDate(ticket.updatedAt)}</time></dd></div>
          </dl>
        </div>
      </header>

      <div className="detail">
        <div className="detail__main">
          <section className="panel" aria-labelledby="description-heading">
            <h2 id="description-heading">Description</h2>
            <p className="user-text">{ticket.description}</p>
          </section>
          <section className="panel" aria-labelledby="comments-heading">
            <h2 id="comments-heading">Comments ({ticket.comments.length})</h2>
            <CommentList comments={ticket.comments} />
            <CommentForm ticketId={ticket.id} name={name} onName={setName} onAdded={showNewComment} />
          </section>
        </div>
        <div className="detail__side">
          <UpdateTicketForm ticket={ticket} name={name} onName={setName} onUpdated={setTicket} />
          <StatusHistory entries={ticket.statusHistory} />
        </div>
      </div>
    </>
  );
}
