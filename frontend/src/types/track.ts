export type TrackStatus = 'MATCHED' | 'NEEDS_REVIEW' | 'UNMATCHED' | 'RESOLVED' | 'SKIPPED';
export type MatchMethod = 'ISRC' | 'FUZZY' | 'NONE';

export interface TrackCandidate {
  trackId: string;
  title: string;
  artists: string | null;
  album: string | null;
  durationMs: number;
  score: number;
}

export interface TrackLine {
  id: string;
  position: number;
  sourceTitle: string | null;
  sourceArtists: string | null;
  sourceAlbum: string | null;
  sourceDurationMs: number;
  sourceIsrc: string | null;
  status: TrackStatus;
  method: MatchMethod;
  score: number;
  targetTrackId: string | null;
  targetTitle: string | null;
  targetArtists: string | null;
  candidates: TrackCandidate[];
}
