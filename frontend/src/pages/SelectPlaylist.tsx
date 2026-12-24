import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { useAuth } from '../hooks/useAuth';
import { useTransferStore } from '../store/transferStore';
import { createTransfer } from '../services/transferService';
import { PlaylistList } from '../components/playlist/PlaylistList';
import { ErrorBanner } from '../components/common/ErrorBanner';
import { PROVIDERS } from '../utils/constants';
import type { Provider } from '../types/provider';
import type { PlaylistSummary } from '../types/playlist';

export function SelectPlaylist() {
  const { connected } = useAuth();
  const goTo = useTransferStore((s) => s.goTo);
  const linked = PROVIDERS.filter((p) => connected.has(p.id));

  const [source, setSource] = useState<Provider | null>(linked[0]?.id ?? null);
  const [target, setTarget] = useState<Provider | null>(linked[1]?.id ?? linked[0]?.id ?? null);
  const [playlist, setPlaylist] = useState<PlaylistSummary | null>(null);
  const [name, setName] = useState('');

  const start = useMutation({
    mutationFn: createTransfer,
    onSuccess: (job) => goTo('progress', job.id),
  });

  function changeSource(p: Provider) {
    setSource(p);
    setPlaylist(null);
  }

  return (
    <main className="page">
      <h1>Choose a playlist</h1>

      <section className="row">
        <label>
          <span>From</span>
          <select value={source ?? ''} onChange={(e) => changeSource(e.target.value as Provider)}>
            {linked.map((p) => (
              <option key={p.id} value={p.id}>
                {p.label}
              </option>
            ))}
          </select>
        </label>
        <label>
          <span>To</span>
          <select value={target ?? ''} onChange={(e) => setTarget(e.target.value as Provider)}>
            {linked.map((p) => (
              <option key={p.id} value={p.id}>
                {p.label}
              </option>
            ))}
          </select>
        </label>
        <button type="button" className="link" onClick={() => goTo('connect')}>
          Connect another service
        </button>
      </section>

      {source && <PlaylistList provider={source} selectedId={playlist?.id ?? null} onSelect={setPlaylist} />}

      {playlist && source && target && (
        <section className="card sticky-footer">
          <label>
            <span>New playlist name</span>
            <input value={name} onChange={(e) => setName(e.target.value)} placeholder={playlist.name} />
          </label>
          <ErrorBanner error={start.error} />
          <button
            type="button"
            disabled={start.isPending}
            onClick={() =>
              start.mutate({
                sourceProvider: source,
                sourcePlaylistId: playlist.id,
                sourcePlaylistName: playlist.name,
                targetProvider: target,
                targetPlaylistName: name.trim() || undefined,
              })
            }
          >
            {start.isPending ? 'Starting…' : `Transfer “${playlist.name}”`}
          </button>
        </section>
      )}
    </main>
  );
}
