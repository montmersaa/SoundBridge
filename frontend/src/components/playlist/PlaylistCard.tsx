import type { PlaylistSummary } from '../../types/playlist';

interface Props {
  playlist: PlaylistSummary;
  selected: boolean;
  onSelect: (p: PlaylistSummary) => void;
}

export function PlaylistCard({ playlist, selected, onSelect }: Props) {
  return (
    <button
      type="button"
      className={`playlist-card ${selected ? 'selected' : ''}`}
      aria-pressed={selected}
      onClick={() => onSelect(playlist)}
    >
      {playlist.imageUrl ? <img src={playlist.imageUrl} alt="" /> : <div className="cover-placeholder" aria-hidden="true">♪</div>}
      <span className="playlist-name">{playlist.name}</span>
      {playlist.trackCount > 0 && <span className="muted small">{playlist.trackCount} tracks</span>}
    </button>
  );
}
