import { useState } from 'react';
import { addComment } from '../api/tickets.js';
import { LIMITS } from '../constants.js';
import { showFieldErrors, toErrorMap } from '../formErrors.js';
import Feedback from './Feedback.jsx';
import FormField from './FormField.jsx';
import SubmitButton from './SubmitButton.jsx';

export default function CommentForm({ ticketId, name, onName, onAdded }) {
  const [body, setBody] = useState('');
  const [errors, setErrors] = useState({});
  const [feedback, setFeedback] = useState({});
  const [saving, setSaving] = useState(false);

  async function handleSubmit(event) {
    event.preventDefault();
    if (saving) return;
    const form = event.currentTarget;

    const found = {};
    if (!name.trim()) found.author = 'Enter your name.';
    if (!body.trim()) found.body = 'Write a comment first.';
    setFeedback({});
    showFieldErrors(form, setErrors, found);
    if (Object.keys(found).length > 0) return;

    setSaving(true);
    try {
      const comment = await addComment(ticketId, { author: name.trim(), body: body.trim() });
      onAdded(comment);
      // Text typed while saving is a new comment: keep it.
      setBody((latest) => (latest === body ? '' : latest));
      setFeedback({ success: 'Comment added.' });
    } catch (error) {
      setFeedback({ error: error.message });
      showFieldErrors(form, setErrors, toErrorMap(error.fieldErrors ?? []));
    } finally {
      setSaving(false);
    }
  }

  return (
    <form className="form comment-form" aria-label="Add a comment" onSubmit={handleSubmit} noValidate>
      <FormField
        label="Comment as"
        name="author"
        value={name}
        error={errors.author}
        maxLength={LIMITS.name}
        autoComplete="name"
        required
        onChange={(event) => onName(event.target.value)}
      />
      <FormField
        label="Comment"
        as="textarea"
        name="body"
        rows={4}
        value={body}
        error={errors.body}
        maxLength={LIMITS.comment}
        required
        onChange={(event) => setBody(event.target.value)}
      />
      <Feedback {...feedback} />
      <SubmitButton saving={saving}>Add comment</SubmitButton>
    </form>
  );
}
