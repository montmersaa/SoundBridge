import { create } from 'zustand';
import { persist } from 'zustand/middleware';
import { DEV_USER_HEADER } from '../utils/constants';

interface AuthState {
  userId: string | null;
  setUserId: (id: string) => void;
  logout: () => void;
}

// Cookies on localhost are shared across ports, so the backend on :8080 sees this during OAuth redirects.
function setDevCookie(value: string | null) {
  document.cookie = value
    ? `${DEV_USER_HEADER}=${encodeURIComponent(value)}; path=/; SameSite=Lax`
    : `${DEV_USER_HEADER}=; path=/; max-age=0`;
}

export const useAuthStore = create<AuthState>()(
  persist(
    (set) => ({
      userId: null,
      setUserId: (id) => {
        setDevCookie(id);
        set({ userId: id });
      },
      logout: () => {
        setDevCookie(null);
        set({ userId: null });
      },
    }),
    {
      name: 'soundbridge-auth',
      onRehydrateStorage: () => (state) => setDevCookie(state?.userId ?? null),
    },
  ),
);
