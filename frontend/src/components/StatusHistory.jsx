import { STATUSES, labelOf } from '../constants.js';
import { formatDate } from '../formatDate.js';

export default function StatusHistory({ entries }) {
  return (
    <section className="panel" aria-labelledby="history-heading">
      <h2 id="history-heading">Status history</h2>
      {entries.length === 0 ? (
        <p className="muted">The status has not changed yet.</p>
      ) : (
        <ol className="history">
          {entries.map((entry) => (
            <li key={entry.id}>
              <p>
                {labelOf(STATUSES, entry.oldStatus)} to <strong>{labelOf(STATUSES, entry.newStatus)}</strong>
              </p>
              <p className="muted">
                {entry.actor}, <time dateTime={entry.changedAt}>{formatDate(entry.changedAt)}</time>
              </p>
            </li>
          ))}
        </ol>
      )}
    </section>
  );
}
