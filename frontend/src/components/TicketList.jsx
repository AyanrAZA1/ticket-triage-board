import { Link } from 'react-router-dom';
import { formatDate } from '../formatDate.js';
import { PriorityBadge, StatusBadge } from './Badge.jsx';

// A list, not a table: the same markup becomes cards on a phone. The column
// titles are for the eye only, so each value also has a hidden label.
export default function TicketList({ tickets }) {
  return (
    <div className="tickets">
      <div className="tickets__head" aria-hidden="true">
        <span>No.</span>
        <span>Ticket</span>
        <span>Priority</span>
        <span>Status</span>
        <span>Assignee</span>
        <span>Created</span>
      </div>
      <ul className="tickets__rows" aria-label="Tickets">
        {tickets.map((ticket) => (
          <li key={ticket.id} className="ticket">
            <span className={`stub stub--${ticket.priority}`}>#{ticket.id}</span>
            <Link className="ticket__title" to={`/tickets/${ticket.id}`}>{ticket.title}</Link>
            <span className="ticket__priority">
              <span className="visually-hidden">Priority: </span>
              <PriorityBadge value={ticket.priority} />
            </span>
            <span className="ticket__status">
              <span className="visually-hidden">Status: </span>
              <StatusBadge value={ticket.status} />
            </span>
            <span className="ticket__assignee">
              <span className="visually-hidden">Assignee: </span>
              {ticket.assignee || <span className="muted">Unassigned</span>}
            </span>
            <span className="ticket__created">
              <span className="visually-hidden">Created: </span>
              <time dateTime={ticket.createdAt}>{formatDate(ticket.createdAt)}</time>
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}
