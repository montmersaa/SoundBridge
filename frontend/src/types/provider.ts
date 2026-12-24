export type Provider = 'SPOTIFY' | 'YOUTUBE_MUSIC' | 'APPLE_MUSIC';

/** One row of GET /api/auth/status: only linked providers are returned. */
export interface ProviderStatus {
  provider: Provider;
  connected: boolean;
  expiresAt: string;
}
