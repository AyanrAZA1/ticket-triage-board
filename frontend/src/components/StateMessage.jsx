// One look for every "nothing to show" case: loading, empty, not found and error.
export default function StateMessage({ kind = 'info', title, text, heading: Heading = 'h2', children }) {
  return (
    <div className={`state state--${kind}`} role={kind === 'error' ? 'alert' : undefined}>
      <Heading className="state__title">{title}</Heading>
      {text && <p>{text}</p>}
      {children && <div className="state__actions">{children}</div>}
    </div>
  );
}
