import { usePlaylists } from '../../hooks/usePlaylists';
import type { Provider } from '../../types/provider';
import type { PlaylistSummary } from '../../types/playlist';
import { Loader } from '../common/Loader';
import { ErrorBanner } from '../common/ErrorBanner';
import { PlaylistCard } from './PlaylistCard';

interface Props {
  provider: Provider;
  selectedId: string | null;
  onSelect: (p: PlaylistSummary) => void;
}

export function PlaylistList({ provider, selectedId, onSelect }: Props) {
  const { data, isLoading, error, refetch } = usePlaylists(provider);

  if (isLoading) return <Loader label="Loading playlists…" />;
  if (error) return <ErrorBanner error={error} onRetry={() => refetch()} />;
  if (!data?.length) return <p className="muted">No playlists found on this account.</p>;

  return (
    <div className="playlist-grid">
      {data.map((p) => (
        <PlaylistCard key={p.id} playlist={p} selected={p.id === selectedId} onSelect={onSelect} />
      ))}
    </div>
  );
}
