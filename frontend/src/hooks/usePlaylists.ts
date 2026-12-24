import { useQuery } from '@tanstack/react-query';
import { getPlaylists } from '../services/playlistService';
import type { Provider } from '../types/provider';

export function usePlaylists(provider: Provider | null) {
  return useQuery({
    queryKey: ['playlists', provider],
    queryFn: () => getPlaylists(provider!),
    enabled: provider !== null,
    staleTime: 60_000,
  });
}
