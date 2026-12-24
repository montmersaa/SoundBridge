import { useQuery } from '@tanstack/react-query';
import { getAuthStatus } from '../services/authService';
import { useAuthStore } from '../store/authStore';
import type { Provider } from '../types/provider';

export function useAuth() {
  const userId = useAuthStore((s) => s.userId);
  const query = useQuery({
    queryKey: ['auth-status', userId],
    queryFn: getAuthStatus,
    enabled: !!userId,
  });
  const connected = new Set<Provider>((query.data ?? []).filter((s) => s.connected).map((s) => s.provider));
  return { ...query, connected, isConnected: (p: Provider) => connected.has(p) };
}
