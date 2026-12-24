import { useEffect } from 'react';
import { useTransferJob } from '../hooks/useTransferJob';
import { useTransferSocket } from '../hooks/useTransferSocket';
import { useTransferStore } from '../store/transferStore';
import { TransferProgressBar } from '../components/transfer/TransferProgressBar';
import { TransferSummaryCard } from '../components/transfer/TransferSummaryCard';
import { Loader } from '../components/common/Loader';
import { ErrorBanner } from '../components/common/ErrorBanner';

export function TransferProgress() {
  const { jobId, goTo, reset } = useTransferStore();
  const live = useTransferSocket(jobId);
  const { data: job, error, refetch } = useTransferJob(jobId, live);

  useEffect(() => {
    if (job?.status === 'COMPLETED') goTo('report');
  }, [job?.status, goTo]);

  if (error) return <main className="page"><ErrorBanner error={error} onRetry={() => refetch()} /></main>;
  if (!job) return <main className="page"><Loader label="Starting transfer…" /></main>;

  return (
    <main className="page">
      <h1>{job.status === 'FAILED' ? 'Transfer failed' : 'Transferring…'}</h1>
      {job.status === 'FAILED' ? (
        <>
          <div className="error-banner" role="alert">{job.errorMessage ?? 'The transfer stopped unexpectedly.'}</div>
          <div className="actions">
            <button type="button" onClick={reset}>Start over</button>
            {job.processedTracks > 0 && (
              <button type="button" className="secondary" onClick={() => goTo('report')}>See what was matched</button>
            )}
          </div>
        </>
      ) : (
        <>
          <TransferProgressBar job={job} />
          <p className="muted small">{live ? '● Live' : 'Checking for updates…'}</p>
        </>
      )}
      <TransferSummaryCard job={job} />
    </main>
  );
}
