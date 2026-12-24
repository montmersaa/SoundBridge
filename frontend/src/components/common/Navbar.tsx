import { useAuthStore } from '../../store/authStore';
import { useTransferStore, type Step } from '../../store/transferStore';

const STEPS: { id: Step; label: string }[] = [
  { id: 'connect', label: 'Connect' },
  { id: 'select', label: 'Choose playlist' },
  { id: 'progress', label: 'Transfer' },
  { id: 'report', label: 'Report' },
];

export function Navbar() {
  const { userId, logout } = useAuthStore();
  const step = useTransferStore((s) => s.step);
  const current = STEPS.findIndex((s) => s.id === step);

  return (
    <header className="navbar">
      <strong className="brand">SoundBridge</strong>
      <ol className="steps">
        {STEPS.map((s, i) => (
          <li key={s.id} className={i === current ? 'current' : i < current ? 'done' : ''}>
            {s.label}
          </li>
        ))}
      </ol>
      <span className="user">
        {userId}
        <button type="button" className="link" onClick={logout}>
          Sign out
        </button>
      </span>
    </header>
  );
}
