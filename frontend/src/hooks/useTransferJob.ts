import { useQuery } from '@tanstack/react-query';
import { getTransfer } from '../services/transferService';
import { TRANSFER_POLL_MS } from '../utils/constants';

/** Polls a transfer while it is pending or running; stops once it finishes. */
export function useTransferJob(jobId: string | null) {
  return useQuery({
    queryKey: ['transfer', jobId],
    queryFn: () => getTransfer(jobId!),
    enabled: jobId !== null,
    refetchInterval: (query) => {
      const status = query.state.data?.status;
      return status === 'COMPLETED' || status === 'FAILED' ? false : TRANSFER_POLL_MS;
    },
  });
}
