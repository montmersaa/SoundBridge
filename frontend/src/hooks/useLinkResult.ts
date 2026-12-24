import { useEffect, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';

const NAMES: Record<string, string> = { spotify: 'Spotify', google: 'YouTube Music' };

export type LinkResult = { ok: boolean; message: string } | null;

/** Reads ?linked=spotify or ?link_error=access_denied&provider=google, set by the backend after an OAuth login. */
function readLinkResult(): LinkResult {
  const params = new URLSearchParams(window.location.search);
  const linked = params.get('linked');
  const error = params.get('link_error');
  if (!linked && !error) return null;
  const name = NAMES[linked ?? params.get('provider') ?? ''] ?? 'the service';
  if (linked) return { ok: true, message: `${name} is connected.` };
  return {
    ok: false,
    message: error === 'access_denied' ? `${name} wasn't connected: access was declined.` : `Connecting ${name} failed (${error}).`,
  };
}

/** The result of returning from a provider login, if any; refreshes connection status and tidies the URL. */
export function useLinkResult(): LinkResult {
  const queryClient = useQueryClient();
  const [result] = useState(readLinkResult);

  useEffect(() => {
    if (!result) return;
    // Stay on the connect screen to show the result (App would otherwise skip ahead to playlists).
    sessionStorage.setItem('sb-seen-connect', '1');
    void queryClient.invalidateQueries({ queryKey: ['auth-status'] });
    window.history.replaceState(null, '', window.location.pathname);
  }, [result, queryClient]);

  return result;
}
