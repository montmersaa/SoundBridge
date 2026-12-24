import { useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { disconnect } from '../../services/authService';
import { errorMessage } from '../../services/api';
import type { Provider } from '../../types/provider';

interface Props {
  provider: Provider;
  label: string;
  connected: boolean;
  onConnect: () => void | Promise<void>;
  note?: string;
}

/** Shared card behind the three provider connect buttons. */
export function ProviderCard({ provider, label, connected, onConnect, note }: Props) {
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function run(action: () => void | Promise<void>) {
    setBusy(true);
    setError(null);
    try {
      await action();
      await queryClient.invalidateQueries({ queryKey: ['auth-status'] });
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className={`card provider-card ${connected ? 'connected' : ''}`}>
      <div>
        <h3>{label}</h3>
        <p className="muted">{connected ? 'Connected' : 'Not connected'}</p>
        {note && <p className="muted small">{note}</p>}
        {error && <p className="error-text">{error}</p>}
      </div>
      {connected ? (
        <button type="button" className="secondary" disabled={busy} onClick={() => run(() => disconnect(provider))}>
          Disconnect
        </button>
      ) : (
        <button type="button" disabled={busy} onClick={() => run(onConnect)}>
          {busy ? 'Connecting…' : 'Connect'}
        </button>
      )}
    </div>
  );
}
