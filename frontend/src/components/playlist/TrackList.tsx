import type { TrackLine } from '../../types/track';
import { formatScore } from '../../utils/formatters';

function how(t: TrackLine): string {
  if (t.status === 'RESOLVED') return 'You picked';
  if (t.method === 'ISRC') return 'Exact (ISRC)';
  return `Similar ${formatScore(t.score)}`;
}

/** Transferred tracks: what the original was, what it was added as, and how it was matched. */
export function TrackList({ tracks }: { tracks: TrackLine[] }) {
  return (
    <table className="tracks">
      <thead>
        <tr>
          <th>Original</th>
          <th>Added as</th>
          <th>How</th>
        </tr>
      </thead>
      <tbody>
        {tracks.map((t) => (
          <tr key={t.id}>
            <td>
              {t.sourceTitle} <span className="muted">— {t.sourceArtists}</span>
            </td>
            <td>
              {t.targetTitle ?? t.targetTrackId} {t.targetArtists && <span className="muted">— {t.targetArtists}</span>}
            </td>
            <td className="muted small">{how(t)}</td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}
