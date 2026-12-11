const BASE_URL = "http://localhost:8080";

export function connectSpotify() {
  window.location.href = `${BASE_URL}/oauth2/authorization/spotify`;
}

export function connectYouTube() {
  window.location.href = `${BASE_URL}/oauth2/authorization/google`;
}

export async function getAuthStatus(userId: string) {
  const res = await fetch(`${BASE_URL}/api/auth/status`, {
    headers: { "X-Debug-User-Id": userId },
  });
  return res.json();
}