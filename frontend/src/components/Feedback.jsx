// Both boxes stay on the page while empty: screen readers only announce
// changes inside a live region that already exists.
export default function Feedback({ success, error }) {
  return (
    <div>
      <div role="status">{success && <p className="feedback feedback--success">{success}</p>}</div>
      <div role="alert">{error && <p className="feedback feedback--error">{error}</p>}</div>
    </div>
  );
}
