import type { TransferJob } from '../../types/transfer';
import { providerLabel } from '../../utils/formatters';

export function TransferSummaryCard({ job }: { job: TransferJob }) {
  return (
    <div className="card">
      <p className="muted">
        {job.sourcePlaylistName ?? 'Playlist'} · {providerLabel(job.sourceProvider)} → {providerLabel(job.targetProvider)} ·
        “{job.targetPlaylistName}”
      </p>
      <dl className="stats">
        <div>
          <dt>Matched</dt>
          <dd className="ok">{job.matchedCount}</dd>
        </div>
        <div>
          <dt>Needs review</dt>
          <dd className="warn">{job.reviewCount}</dd>
        </div>
        <div>
          <dt>Not found</dt>
          <dd className="bad">{job.unmatchedCount}</dd>
        </div>
        <div>
          <dt>Total</dt>
          <dd>{job.totalTracks}</dd>
        </div>
      </dl>
    </div>
  );
}
