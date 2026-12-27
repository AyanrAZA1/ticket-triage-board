import { useState } from 'react';

const KEY = 'triage.yourName';

function readName() {
  try {
    return localStorage.getItem(KEY) ?? '';
  } catch {
    return ''; // Some browsers block storage, for example in strict privacy settings.
  }
}

// There is no login, so the browser remembers who is working on the tickets.
export function useStoredName() {
  const [name, setName] = useState(readName);

  function changeName(newName) {
    setName(newName);
    try {
      localStorage.setItem(KEY, newName);
    } catch {
      // Storage is blocked: the name works for now, it is just not remembered.
    }
  }

  return [name, changeName];
}
