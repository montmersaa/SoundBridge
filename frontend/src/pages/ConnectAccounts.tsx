import { useAuth } from '../hooks/useAuth';
import { useLinkResult } from '../hooks/useLinkResult';
import { useTransferStore } from '../store/transferStore';
import { SpotifyConnectButton } from '../components/auth/SpotifyConnectButton';
import { AppleMusicConnectButton } from '../components/auth/AppleMusicConnectButton';
import { YouTubeConnectButton } from '../components/auth/YouTubeConnectButton';
import { Loader } from '../components/common/Loader';
import { ErrorBanner } from '../components/common/ErrorBanner';

export function ConnectAccounts() {
  const { isLoading, error, refetch, isConnected, connected } = useAuth();
  const goTo = useTransferStore((s) => s.goTo);
  const linkResult = useLinkResult();

  return (
    <main className="page">
      <h1>Connect your services</h1>
      <p className="muted">Connect the service you're moving from and the one you're moving to.</p>
      {linkResult && (
        <div className={linkResult.ok ? 'notice' : 'error-banner'} role="status">
          {linkResult.message}
        </div>
      )}
      {isLoading ? (
        <Loader />
      ) : (
        <>
          <ErrorBanner error={error} onRetry={() => refetch()} />
          <div className="provider-grid">
            <SpotifyConnectButton connected={isConnected('SPOTIFY')} />
            <AppleMusicConnectButton connected={isConnected('APPLE_MUSIC')} />
            <YouTubeConnectButton connected={isConnected('YOUTUBE_MUSIC')} />
          </div>
        </>
      )}
      <div className="actions end">
        <button type="button" disabled={connected.size === 0} onClick={() => goTo('select')}>
          Continue
        </button>
      </div>
    </main>
  );
}
