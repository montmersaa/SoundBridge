const BASE_URL = "http://localhost:8080";

export async function connectAppleMusic(userId: string) {
  const tokenRes = await fetch(`${BASE_URL}/api/auth/apple/developer-token`);
  const { developerToken } = await tokenRes.json();

  // @ts-ignore - MusicKit loaded via CDN script tag in index.html
  await window.MusicKit.configure({
    developerToken,
    app: { name: "SoundBridge", build: "1.0.0" },
  });

  // @ts-ignore
  const musicUserToken = await window.MusicKit.getInstance().authorize();

  await fetch(`${BASE_URL}/api/auth/apple/music-user-token`, {
    method: "POST",
    headers: { "Content-Type": "application/json", "X-Debug-User-Id": userId },
    body: JSON.stringify({ musicUserToken }),
  });
}