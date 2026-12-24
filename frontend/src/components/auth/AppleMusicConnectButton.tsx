import { connectAppleMusic } from '../../services/musickit';
import { ProviderCard } from './ProviderCard';

export function AppleMusicConnectButton({ connected }: { connected: boolean }) {
  return <ProviderCard provider="APPLE_MUSIC" label="Apple Music" connected={connected} onConnect={connectAppleMusic} />;
}
