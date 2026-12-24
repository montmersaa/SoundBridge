export interface PlaylistSummary {
  id: string;
  name: string;
  description: string;
  /** 0 when the provider doesn't report it (Apple Music library playlists). */
  trackCount: number;
  imageUrl: string | null;
}
