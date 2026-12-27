import { exportUrl } from '../api/tickets.js';
import { LIMITS, PRIORITIES, STATUSES } from '../constants.js';
import FormField from './FormField.jsx';

export default function TicketFilters({ filters, searchText, hasFilters, searchRef, onSearchText, onFilter, onClear }) {
  return (
    <form className="filters" role="search" aria-label="Filter tickets" onSubmit={(event) => event.preventDefault()}>
      <FormField
        label="Search"
        type="search"
        ref={searchRef}
        maxLength={LIMITS.search}
        placeholder="Title or description"
        value={searchText}
        onChange={(event) => onSearchText(event.target.value)}
      />
      <FormField
        label="Status"
        as="select"
        value={filters.status}
        onChange={(event) => onFilter({ status: event.target.value })}
      >
        <option value="">All statuses</option>
        {STATUSES.map(({ value, label }) => <option key={value} value={value}>{label}</option>)}
      </FormField>
      <FormField
        label="Priority"
        as="select"
        value={filters.priority}
        onChange={(event) => onFilter({ priority: event.target.value })}
      >
        <option value="">All priorities</option>
        {PRIORITIES.map(({ value, label }) => <option key={value} value={value}>{label}</option>)}
      </FormField>
      <div className="filters__actions">
        {hasFilters && (
          <button type="button" className="button button--quiet" onClick={onClear}>Clear filters</button>
        )}
        {/* "download" keeps the app open even when the server answers with an error. */}
        <a className="button button--quiet" href={exportUrl(filters)} download="tickets.csv">Export CSV</a>
      </div>
    </form>
  );
}
