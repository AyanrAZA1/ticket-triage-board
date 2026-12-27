import { useState } from 'react';
import { updateTicket } from '../api/tickets.js';
import { LIMITS, PRIORITIES, STATUSES } from '../constants.js';
import { showFieldErrors, toErrorMap } from '../formErrors.js';
import Feedback from './Feedback.jsx';
import FormField from './FormField.jsx';
import SubmitButton from './SubmitButton.jsx';

export default function UpdateTicketForm({ ticket, name, onName, onUpdated }) {
  // Only the fields the user touched. The rest always shows the latest ticket.
  const [edits, setEdits] = useState({});
  const [errors, setErrors] = useState({});
  const [feedback, setFeedback] = useState({});
  const [saving, setSaving] = useState(false);

  const current = { status: ticket.status, priority: ticket.priority, assignee: ticket.assignee ?? '' };
  const values = { ...current, ...edits };

  function handleChange(event) {
    const { name: field, value } = event.target;
    setEdits((previous) => ({ ...previous, [field]: value }));
    setFeedback({});
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (saving) return;
    const form = event.currentTarget;

    // Sending only real changes means we cannot undo what a colleague changed meanwhile.
    const changes = {};
    if (values.status !== current.status) changes.status = values.status;
    if (values.priority !== current.priority) changes.priority = values.priority;
    if (values.assignee.trim() !== current.assignee) changes.assignee = values.assignee.trim();

    setErrors({});
    if (Object.keys(changes).length === 0) {
      setFeedback({ error: 'Nothing to save yet. Change the status, priority or assignee first.' });
      return;
    }

    // Without a name the server writes its own default into the history.
    if (name.trim()) changes.actor = name.trim();

    setSaving(true);
    setFeedback({});
    try {
      const updated = await updateTicket(ticket.id, changes);
      onUpdated(updated);
      // Changes made while saving are not sent yet: keep them.
      setEdits((latest) => (latest === edits ? {} : latest));
      setFeedback({ success: 'Changes saved.' });
    } catch (error) {
      setFeedback({ error: error.message });
      showFieldErrors(form, setErrors, toErrorMap(error.fieldErrors ?? []));
    } finally {
      setSaving(false);
    }
  }

  return (
    <form className="panel form" aria-labelledby="update-heading" onSubmit={handleSubmit} noValidate>
      <h2 id="update-heading">Update ticket</h2>
      <FormField label="Status" as="select" name="status" value={values.status} error={errors.status} onChange={handleChange}>
        {STATUSES.map(({ value, label }) => <option key={value} value={value}>{label}</option>)}
      </FormField>
      <FormField label="Priority" as="select" name="priority" value={values.priority} error={errors.priority} onChange={handleChange}>
        {PRIORITIES.map(({ value, label }) => <option key={value} value={value}>{label}</option>)}
      </FormField>
      <FormField
        label="Assignee"
        name="assignee"
        value={values.assignee}
        error={errors.assignee}
        maxLength={LIMITS.name}
        autoComplete="off"
        hint="Leave empty for no assignee."
        onChange={handleChange}
      />
      <FormField
        label="Your name"
        name="actor"
        value={name}
        error={errors.actor}
        maxLength={LIMITS.name}
        autoComplete="name"
        hint="Shown in the status history. Remembered in this browser."
        onChange={(event) => onName(event.target.value)}
      />
      <Feedback {...feedback} />
      <SubmitButton saving={saving}>Save changes</SubmitButton>
    </form>
  );
}
