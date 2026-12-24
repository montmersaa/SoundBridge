import { api } from './api';
import { API_BASE_URL } from '../utils/constants';
import type { Provider, ProviderStatus } from '../types/provider';

// Full-page redirects into Spring's OAuth flow; the dev user travels as a cookie (see authStore).
export function connectSpotify() {
  window.location.href = `${API_BASE_URL}/oauth2/authorization/spotify`;
}

export function connectYouTube() {
  window.location.href = `${API_BASE_URL}/oauth2/authorization/google`;
}

export async function getAuthStatus(): Promise<ProviderStatus[]> {
  return (await api.get<ProviderStatus[]>('/api/auth/status')).data;
}

export async function disconnect(provider: Provider): Promise<void> {
  await api.delete(`/api/auth/${provider}`);
}
