import { useEffect, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { subscribeToUserQueue } from '../services/websocket';
import type { TransferJob } from '../types/transfer';

/**
 * Live transfer updates over WebSocket, written straight into the react-query cache that
 * useTransferJob reads. Returns whether the socket is connected, so polling can back off.
 */
export function useTransferSocket(jobId: string | null): boolean {
  const queryClient = useQueryClient();
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    if (!jobId) return;
    const close = subscribeToUserQueue(
      '/queue/transfers',
      (body) => {
        const job = body as TransferJob;
        if (job.id === jobId) queryClient.setQueryData(['transfer', jobId], job);
      },
      setConnected,
    );
    return () => {
      close();
      setConnected(false);
    };
  }, [jobId, queryClient]);

  return connected;
}
