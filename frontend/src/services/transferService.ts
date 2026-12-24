import { api } from './api';
import type { CreateTransferRequest, ResolveTrackRequest, TransferJob, TransferReport } from '../types/transfer';
import type { TrackLine } from '../types/track';

export async function createTransfer(req: CreateTransferRequest): Promise<TransferJob> {
  return (await api.post<TransferJob>('/api/transfers', req)).data;
}

export async function listTransfers(): Promise<TransferJob[]> {
  return (await api.get<TransferJob[]>('/api/transfers')).data;
}

export async function getTransfer(id: string): Promise<TransferJob> {
  return (await api.get<TransferJob>(`/api/transfers/${id}`)).data;
}

export async function getReport(id: string): Promise<TransferReport> {
  return (await api.get<TransferReport>(`/api/transfers/${id}/report`)).data;
}

export async function resolveTrack(jobId: string, trackId: string, req: ResolveTrackRequest): Promise<TrackLine> {
  return (await api.post<TrackLine>(`/api/transfers/${jobId}/tracks/${trackId}/resolve`, req)).data;
}
