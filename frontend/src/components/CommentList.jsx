import { formatDate } from '../formatDate.js';

export default function CommentList({ comments }) {
  if (comments.length === 0) {
    return <p className="muted">No comments yet. Add the first one below.</p>;
  }

  return (
    <ol className="comments" aria-label="Comments">
      {comments.map((comment) => (
        <li key={comment.id}>
          <p className="comments__meta">
            <strong>{comment.author}</strong>
            <time dateTime={comment.createdAt}>{formatDate(comment.createdAt)}</time>
          </p>
          <p className="user-text">{comment.body}</p>
        </li>
      ))}
    </ol>
  );
}
