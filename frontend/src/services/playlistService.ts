import { api } from './api';
import type { Provider } from '../types/provider';
import type { PlaylistSummary } from '../types/playlist';

export async function getPlaylists(provider: Provider): Promise<PlaylistSummary[]> {
  return (await api.get<PlaylistSummary[]>(`/api/providers/${provider}/playlists`)).data;
}
