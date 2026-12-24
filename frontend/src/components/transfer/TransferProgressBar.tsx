import type { TransferJob } from '../../types/transfer';

export function TransferProgressBar({ job }: { job: TransferJob }) {
  const pct = job.totalTracks > 0 ? Math.round((job.processedTracks / job.totalTracks) * 100) : 0;
  const label =
    job.status === 'PENDING'
      ? 'Starting…'
      : job.totalTracks === 0 && job.status === 'RUNNING'
        ? 'Reading playlist…'
        : `${job.processedTracks} of ${job.totalTracks} tracks matched`;

  return (
    <div className="progress">
      <div
        className="progress-track"
        role="progressbar"
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={pct}
        aria-label="Transfer progress"
      >
        <div className="progress-fill" style={{ width: `${pct}%` }} />
      </div>
      <p className="muted">{label}</p>
    </div>
  );
}
