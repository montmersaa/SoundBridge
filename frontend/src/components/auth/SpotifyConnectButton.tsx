import { connectSpotify } from '../../services/authService';
import { ProviderCard } from './ProviderCard';

export function SpotifyConnectButton({ connected }: { connected: boolean }) {
  return <ProviderCard provider="SPOTIFY" label="Spotify" connected={connected} onConnect={connectSpotify} />;
}
