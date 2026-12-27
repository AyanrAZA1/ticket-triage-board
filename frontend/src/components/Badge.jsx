import { PRIORITIES, STATUSES, labelOf } from '../constants.js';

// The word carries the meaning. Colour and shape only make it faster to scan.
export function StatusBadge({ value }) {
  return (
    <span className={`status status--${value}`}>
      <span className="status__dot" aria-hidden="true" />
      {labelOf(STATUSES, value)}
    </span>
  );
}

export function PriorityBadge({ value }) {
  const level = PRIORITIES.findIndex((priority) => priority.value === value);
  return (
    <span className={`priority priority--${value}`}>
      <span className="priority__bars" aria-hidden="true">
        {PRIORITIES.map((priority, index) => (
          <span key={priority.value} className={index <= level ? 'is-filled' : undefined} />
        ))}
      </span>
      {labelOf(PRIORITIES, value)}
    </span>
  );
}
