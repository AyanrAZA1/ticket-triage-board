export default function Pagination({ page, totalPages, onPage }) {
  if (totalPages <= 1) return null;

  // aria-disabled instead of disabled, so the button keeps keyboard focus on the last page.
  const isFirst = page <= 1;
  const isLast = page >= totalPages;

  return (
    <nav className="pagination" aria-label="Pages">
      <button type="button" className="button button--quiet" aria-disabled={isFirst} onClick={() => !isFirst && onPage(page - 1)}>
        Previous
      </button>
      <span>Page {page} of {totalPages}</span>
      <button type="button" className="button button--quiet" aria-disabled={isLast} onClick={() => !isLast && onPage(page + 1)}>
        Next
      </button>
    </nav>
  );
}
