import { api } from './api';

interface MusicKitInstance {
  authorize(): Promise<string>;
}

interface MusicKitGlobal {
  configure(options: { developerToken: string; app: { name: string; build: string } }): Promise<MusicKitInstance>;
  getInstance(): MusicKitInstance;
}

declare global {
  interface Window {
    MusicKit?: MusicKitGlobal; // loaded from Apple's CDN in index.html
  }
}

export async function connectAppleMusic(): Promise<void> {
  if (!window.MusicKit) {
    throw new Error('MusicKit has not loaded yet. Check your connection and try again.');
  }
  const { developerToken } = (await api.get<{ developerToken: string }>('/api/auth/apple/developer-token')).data;
  await window.MusicKit.configure({ developerToken, app: { name: 'SoundBridge', build: '1.0.0' } });
  const musicUserToken = await window.MusicKit.getInstance().authorize();
  await api.post('/api/auth/apple/music-user-token', { musicUserToken });
}
