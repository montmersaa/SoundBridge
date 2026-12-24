import { useState, type FormEvent } from 'react';
import { useAuthStore } from '../store/authStore';

/** Dev sign-in: any id works until real accounts exist. */
export function Login() {
  const setUserId = useAuthStore((s) => s.setUserId);
  const [value, setValue] = useState('');

  function submit(e: FormEvent) {
    e.preventDefault();
    if (value.trim()) setUserId(value.trim());
  }

  return (
    <main className="page narrow">
      <h1>SoundBridge</h1>
      <p className="muted">Move a playlist between Spotify, Apple Music and YouTube Music.</p>
      <form className="card" onSubmit={submit}>
        <label>
          <span>Your name or a test id</span>
          <input autoFocus value={value} onChange={(e) => setValue(e.target.value)} placeholder="e.g. test-user" />
        </label>
        <button type="submit" disabled={!value.trim()}>
          Continue
        </button>
        <p className="muted small">Development sign-in. Real accounts come later.</p>
      </form>
    </main>
  );
}
