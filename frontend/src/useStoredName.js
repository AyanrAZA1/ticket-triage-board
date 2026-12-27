import { useState } from 'react';

const KEY = 'triage.yourName';

// There is no login, so the browser remembers who is working on the tickets.
export function useStoredName() {
  const [name, setName] = useState(() => localStorage.getItem(KEY) ?? '');

  function changeName(newName) {
    setName(newName);
    localStorage.setItem(KEY, newName);
  }

  return [name, changeName];
}
