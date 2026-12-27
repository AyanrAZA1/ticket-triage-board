const formatter = new Intl.DateTimeFormat(undefined, { dateStyle: 'medium', timeStyle: 'short' });

// The API sends UTC. The browser shows it in the user's own time zone.
export function formatDate(isoText) {
  return formatter.format(new Date(isoText));
}
