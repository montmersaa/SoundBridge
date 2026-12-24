import { connectYouTube } from '../../services/authService';
import { ProviderCard } from './ProviderCard';

export function YouTubeConnectButton({ connected }: { connected: boolean }) {
  return (
    <ProviderCard
      provider="YOUTUBE_MUSIC"
      label="YouTube Music"
      connected={connected}
      onConnect={connectYouTube}
      note="No ISRC codes on YouTube, so expect more songs to review."
    />
  );
}
