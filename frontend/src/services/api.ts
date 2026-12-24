import axios, { isAxiosError } from 'axios';
import { API_BASE_URL, DEV_USER_HEADER } from '../utils/constants';
import { useAuthStore } from '../store/authStore';

export const api = axios.create({ baseURL: API_BASE_URL, withCredentials: true });

api.interceptors.request.use((config) => {
  const userId = useAuthStore.getState().userId;
  if (userId) config.headers.set(DEV_USER_HEADER, userId);
  return config;
});

/** Reads Spring's error body ({ status, error, message, path }), not the generic axios message. */
export function errorMessage(err: unknown): string {
  if (isAxiosError(err)) {
    const body = err.response?.data as { message?: string; error?: string } | undefined;
    if (body?.message) return body.message;
    if (body?.error) return `${err.response?.status} ${body.error}`;
    if (!err.response) return 'Cannot reach the SoundBridge server. Is the backend running?';
  }
  return err instanceof Error ? err.message : 'Something went wrong';
}
