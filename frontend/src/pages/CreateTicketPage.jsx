import { useEffect, useRef, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { createTicket } from '../api/tickets.js';
import Feedback from '../components/Feedback.jsx';
import FormField from '../components/FormField.jsx';
import SubmitButton from '../components/SubmitButton.jsx';
import { LIMITS, PRIORITIES } from '../constants.js';
import { showFieldErrors, toErrorMap } from '../formErrors.js';
import { usePageTitle } from '../usePageTitle.js';

const EMPTY = { title: '', description: '', priority: 'MEDIUM', assignee: '' };

// Quick answers for the user. The server checks everything again.
function validate(ticket) {
  const errors = {};
  if (!ticket.title) errors.title = 'Enter a title.';
  else if (ticket.title.length > LIMITS.title) errors.title = `Use at most ${LIMITS.title} characters.`;
  if (!ticket.description) errors.description = 'Describe the problem.';
  else if (ticket.description.length > LIMITS.description) {
    errors.description = `Use at most ${LIMITS.description} characters.`;
  }
  if (ticket.assignee.length > LIMITS.name) errors.assignee = `Use at most ${LIMITS.name} characters.`;
  return errors;
}

export default function CreateTicketPage() {
  usePageTitle('New ticket');
  const navigate = useNavigate();
  const [values, setValues] = useState(EMPTY);
  const [errors, setErrors] = useState({});
  const [failure, setFailure] = useState('');
  const [saving, setSaving] = useState(false);

  // The user may leave while the ticket is being saved. Then they must not be pulled back.
  const isOpen = useRef(false);
  useEffect(() => {
    isOpen.current = true;
    return () => { isOpen.current = false; };
  }, []);

  function handleChange(event) {
    const { name, value } = event.target;
    setValues((previous) => ({ ...previous, [name]: value }));
  }

  async function handleSubmit(event) {
    event.preventDefault();
    if (saving) return;
    const form = event.currentTarget;

    const ticket = {
      title: values.title.trim(),
      description: values.description.trim(),
      priority: values.priority,
      assignee: values.assignee.trim(),
    };
    const found = validate(ticket);
    setFailure('');
    showFieldErrors(form, setErrors, found);
    if (Object.keys(found).length > 0) return;

    setSaving(true);
    try {
      const created = await createTicket(ticket);
      if (!isOpen.current) return;
      // "replace": Back then goes to the list, not to the form that was already sent.
      navigate(`/tickets/${created.id}`, { replace: true });
    } catch (error) {
      if (!isOpen.current) return;
      setFailure(error.message);
      setSaving(false);
      showFieldErrors(form, setErrors, toErrorMap(error.fieldErrors ?? []));
    }
  }

  return (
    <>
      <Link className="back-link" to="/">All tickets</Link>
      <h1>New ticket</h1>
      <form className="panel form form--narrow" aria-label="New ticket" onSubmit={handleSubmit} noValidate>
        <FormField
          label="Title"
          name="title"
          value={values.title}
          error={errors.title}
          hint={`One line that names the problem. ${values.title.trim().length} of ${LIMITS.title} characters.`}
          required
          onChange={handleChange}
        />
        <FormField
          label="Description"
          as="textarea"
          name="description"
          rows={7}
          value={values.description}
          error={errors.description}
          hint="What happened, what was expected, and how to see it again."
          required
          onChange={handleChange}
        />
        <FormField label="Priority" as="select" name="priority" value={values.priority} error={errors.priority} onChange={handleChange}>
          {PRIORITIES.map(({ value, label }) => <option key={value} value={value}>{label}</option>)}
        </FormField>
        <FormField
          label="Assignee (optional)"
          name="assignee"
          value={values.assignee}
          error={errors.assignee}
          autoComplete="off"
          onChange={handleChange}
        />
        <Feedback error={failure} />
        <SubmitButton saving={saving}>Create ticket</SubmitButton>
      </form>
    </>
  );
}
