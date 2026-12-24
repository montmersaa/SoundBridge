import type { Provider } from './provider';
import type { TrackLine } from './track';

export type TransferStatus = 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED';

export interface TransferJob {
  id: string;
  sourceProvider: Provider;
  sourcePlaylistId: string;
  sourcePlaylistName: string | null;
  targetProvider: Provider;
  targetPlaylistId: string | null;
  targetPlaylistName: string;
  status: TransferStatus;
  totalTracks: number;
  processedTracks: number;
  matchedCount: number;
  reviewCount: number;
  unmatchedCount: number;
  errorMessage: string | null;
  createdAt: string;
  startedAt: string | null;
  finishedAt: string | null;
}

export interface TransferReport {
  job: TransferJob;
  matched: TrackLine[];
  resolved: TrackLine[];
  needsReview: TrackLine[];
  unmatched: TrackLine[];
  skipped: TrackLine[];
}

export interface CreateTransferRequest {
  sourceProvider: Provider;
  sourcePlaylistId: string;
  sourcePlaylistName?: string;
  targetProvider: Provider;
  targetPlaylistName?: string;
}

/** Either pick a target track or skip this one. */
export type ResolveTrackRequest =
  | { targetTrackId: string; skip: false }
  | { targetTrackId: null; skip: true };
