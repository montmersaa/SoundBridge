import type { Provider } from '../types/provider';

// 127.0.0.1, not localhost: Spotify only accepts loopback-IP redirect URIs, and the OAuth session and
// dev-user cookie only work if the app and the backend share that host.
export const API_BASE_URL: string = import.meta.env.VITE_API_BASE_URL ?? 'http://127.0.0.1:8080';

/** Temporary dev identity until real accounts exist; see backend DevUserAuthFilter. */
export const DEV_USER_HEADER = 'X-Debug-User-Id';

export const PROVIDERS: { id: Provider; label: string }[] = [
  { id: 'SPOTIFY', label: 'Spotify' },
  { id: 'APPLE_MUSIC', label: 'Apple Music' },
  { id: 'YOUTUBE_MUSIC', label: 'YouTube Music' },
];

/** How often the progress screen polls a running transfer when there is no live connection. */
export const TRANSFER_POLL_MS = 1500;

/** Safety-net polling while WebSocket updates are arriving. */
export const TRANSFER_POLL_LIVE_MS = 10_000;
