// aria-disabled instead of disabled: a disabled button loses keyboard focus while
// saving. Each form ignores a second submit itself.
export default function SubmitButton({ saving, children }) {
  return (
    <button type="submit" className="button" aria-disabled={saving}>
      {saving ? 'Saving…' : children}
    </button>
  );
}
