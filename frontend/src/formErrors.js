import { flushSync } from 'react-dom';

// [{ field, message }] from the server becomes { field: message } for the form.
export function toErrorMap(fieldErrors) {
  return Object.fromEntries(fieldErrors.map(({ field, message }) => [field, message]));
}

// Shows the errors and moves focus to the first wrong field. flushSync makes React
// update the page immediately, so the field is already marked when we look for it.
export function showFieldErrors(form, setErrors, errors) {
  flushSync(() => setErrors(errors));
  form.querySelector('[aria-invalid="true"]')?.focus();
}
