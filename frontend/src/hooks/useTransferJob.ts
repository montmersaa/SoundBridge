import { useQuery } from '@tanstack/react-query';
import { getTransfer } from '../services/transferService';
import { TRANSFER_POLL_MS, TRANSFER_POLL_LIVE_MS } from '../utils/constants';

/**
 * A transfer's status. While it runs, polls quickly, or slowly as a safety net when the
 * WebSocket is pushing updates (`live`). Stops once the transfer finishes.
 */
export function useTransferJob(jobId: string | null, live = false) {
  return useQuery({
    queryKey: ['transfer', jobId],
    queryFn: () => getTransfer(jobId!),
    enabled: jobId !== null,
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      if (status === 'COMPLETED' || status === 'FAILED') return false;
      return live ? TRANSFER_POLL_LIVE_MS : TRANSFER_POLL_MS;
    },
  });
}
