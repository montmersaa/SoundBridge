import { useQuery } from '@tanstack/react-query';
import { getReport } from '../services/transferService';
import { useTransferStore } from '../store/transferStore';
import { TransferSummaryCard } from '../components/transfer/TransferSummaryCard';
import { UnmatchedTrackResolver } from '../components/transfer/UnmatchedTrackResolver';
import { Loader } from '../components/common/Loader';
import { ErrorBanner } from '../components/common/ErrorBanner';
import type { TrackLine } from '../types/track';
import { formatScore } from '../utils/formatters';

function TrackTable({ tracks }: { tracks: TrackLine[] }) {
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
            <td className="muted small">
              {t.status === 'RESOLVED' ? 'You picked' : t.method === 'ISRC' ? 'Exact (ISRC)' : `Similar ${formatScore(t.score)}`}
            </td>
          </tr>
        ))}
      </tbody>
    </table>
  );
}

export function TransferReport() {
  const { jobId, reset } = useTransferStore();
  const { data, isLoading, error, refetch } = useQuery({
    queryKey: ['report', jobId],
    queryFn: () => getReport(jobId!),
    enabled: jobId !== null,
  });

  if (isLoading) return <main className="page"><Loader label="Loading report…" /></main>;
  if (error || !data) return <main className="page"><ErrorBanner error={error} onRetry={() => refetch()} /></main>;

  const toReview = [...data.needsReview, ...data.unmatched];
  const added = [...data.matched, ...data.resolved];

  return (
    <main className="page">
      <h1>Transfer report</h1>
      <TransferSummaryCard job={data.job} />

      {toReview.length > 0 && (
        <section>
          <h2>Needs your decision ({toReview.length})</h2>
          <p className="muted">These songs weren't a confident match. Pick the right one, or skip it.</p>
          <ul className="resolver-list">
            {toReview.map((t) => (
              <UnmatchedTrackResolver key={t.id} jobId={data.job.id} track={t} />
            ))}
          </ul>
        </section>
      )}

      <section>
        <h2>Added ({added.length})</h2>
        {added.length > 0 ? <TrackTable tracks={added} /> : <p className="muted">Nothing was added.</p>}
      </section>

      {data.skipped.length > 0 && (
        <details>
          <summary>Skipped ({data.skipped.length})</summary>
          <ul>
            {data.skipped.map((t) => (
              <li key={t.id}>
                {t.sourceTitle} <span className="muted">— {t.sourceArtists}</span>
              </li>
            ))}
          </ul>
        </details>
      )}

      <div className="actions">
        <button type="button" onClick={reset}>Transfer another playlist</button>
      </div>
    </main>
  );
}
