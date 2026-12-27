export const STATUSES = [
  { value: 'OPEN', label: 'Open' },
  { value: 'IN_PROGRESS', label: 'In progress' },
  { value: 'RESOLVED', label: 'Resolved' },
  { value: 'CLOSED', label: 'Closed' },
];

export const PRIORITIES = [
  { value: 'LOW', label: 'Low' },
  { value: 'MEDIUM', label: 'Medium' },
  { value: 'HIGH', label: 'High' },
  { value: 'URGENT', label: 'Urgent' },
];

export const PAGE_SIZE = 10;

// The same limits as the server, see docs/API.md.
export const LIMITS = { title: 120, description: 4000, name: 80, comment: 2000, search: 200 };

export function labelOf(options, value) {
  return options.find((option) => option.value === value)?.label ?? value;
}
