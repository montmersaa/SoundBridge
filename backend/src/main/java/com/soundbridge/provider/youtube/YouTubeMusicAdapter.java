package com.soundbridge.provider.youtube;

import com.fasterxml.jackson.databind.JsonNode;
import com.soundbridge.common.dto.PlaylistSummary;
import com.soundbridge.common.dto.Provider;
import com.soundbridge.matching.NormalizedTrack;
import com.soundbridge.provider.StreamingProviderAdapter;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * YouTube Music via the YouTube Data API v3 (there is no official YouTube Music API).
 * Tracks are videos: no ISRC, and artist/title are inferred from the video title and channel.
 *
 * <p>Quota: the default project quota is 10,000 units/day. search.list costs 100, playlistItems.insert
 * and playlists.insert cost 50, list calls cost 1. A 100-track transfer INTO YouTube costs about
 * 15,000 units (search + insert per track), so it needs a quota increase before real use.
 */
@Component
public class YouTubeMusicAdapter implements StreamingProviderAdapter {

    private static final String REGISTRATION_ID = "google";
    private static final int PAGE_SIZE = 50;
    private static final String MUSIC_CATEGORY = "10";

    // "Artist - Title", "Artist – Title", "Artist — Title"
    private static final Pattern ARTIST_TITLE = Pattern.compile("\\s[-–—]\\s");
    private static final Pattern CHANNEL_NOISE = Pattern.compile("(?i)\\s*-\\s*topic$|vevo$|\\s+official$");

    private final RestClient http;
    private final OAuth2AuthorizedClientManager clientManager;

    public YouTubeMusicAdapter(RestClient.Builder builder, OAuth2AuthorizedClientManager clientManager) {
        this.http = builder.baseUrl("https://www.googleapis.com/youtube/v3").build();
        this.clientManager = clientManager;
    }

    @Override
    public Provider provider() {
        return Provider.YOUTUBE_MUSIC;
    }

    @Override
    public List<PlaylistSummary> getPlaylists(String userId) {
        String token = token(userId);
        return paged(token, "/playlists?part=snippet,contentDetails&mine=true&maxResults=" + PAGE_SIZE).stream()
                .map(p -> new PlaylistSummary(
                        p.path("id").asText(),
                        p.path("snippet").path("title").asText(),
                        p.path("snippet").path("description").asText(""),
                        p.path("contentDetails").path("itemCount").asInt(),
                        p.path("snippet").path("thumbnails").path("medium").path("url").asText(null)))
                .toList();
    }

    @Override
    public List<NormalizedTrack> getPlaylistTracks(String userId, String playlistId) {
        String token = token(userId);
        List<JsonNode> items = paged(token, "/playlistItems?part=snippet,contentDetails&maxResults=" + PAGE_SIZE
                + "&playlistId=" + playlistId);
        List<String> videoIds = items.stream()
                .map(i -> i.path("contentDetails").path("videoId").asText(null))
                .filter(id -> id != null)
                .toList();
        Map<String, Long> durations = durations(token, videoIds);
        return items.stream()
                .filter(i -> i.path("contentDetails").hasNonNull("videoId"))
                // deleted/private videos keep a placeholder entry with no owner channel
                .filter(i -> i.path("snippet").hasNonNull("videoOwnerChannelTitle"))
                .map(i -> {
                    String videoId = i.path("contentDetails").path("videoId").asText();
                    return toTrack(videoId, i.path("snippet").path("title").asText(),
                            i.path("snippet").path("videoOwnerChannelTitle").asText(), durations.getOrDefault(videoId, 0L));
                })
                .toList();
    }

    @Override
    public List<NormalizedTrack> searchTracks(String userId, String query, int limit) {
        String token = token(userId);
        JsonNode body = http.get()
                .uri(b -> b.path("/search")
                        .queryParam("part", "snippet")
                        .queryParam("type", "video")
                        .queryParam("videoCategoryId", MUSIC_CATEGORY)
                        .queryParam("q", query)
                        .queryParam("maxResults", Math.min(limit, PAGE_SIZE))
                        .build())
                .headers(h -> h.setBearerAuth(token))
                .retrieve()
                .body(JsonNode.class);
        List<JsonNode> results = new ArrayList<>();
        body.path("items").forEach(results::add);
        Map<String, Long> durations = durations(token,
                results.stream().map(r -> r.path("id").path("videoId").asText()).toList());
        return results.stream()
                .map(r -> {
                    String videoId = r.path("id").path("videoId").asText();
                    return toTrack(videoId, r.path("snippet").path("title").asText(),
                            r.path("snippet").path("channelTitle").asText(), durations.getOrDefault(videoId, 0L));
                })
                .toList();
    }

    /** YouTube exposes no ISRC, so matching always falls through to fuzzy search. */
    @Override
    public Optional<NormalizedTrack> findByIsrc(String userId, String isrc) {
        return Optional.empty();
    }

    @Override
    public String createPlaylist(String userId, String name, String description) {
        JsonNode created = http.post()
                .uri("/playlists?part=snippet,status")
                .headers(h -> h.setBearerAuth(token(userId)))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "snippet", Map.of("title", name, "description", description == null ? "" : description),
                        "status", Map.of("privacyStatus", "private")))
                .retrieve()
                .body(JsonNode.class);
        return created.path("id").asText();
    }

    /** The API has no batch insert: one call (50 quota units) per video. */
    @Override
    public void addTracks(String userId, String playlistId, List<String> providerTrackIds) {
        String token = token(userId);
        for (String videoId : providerTrackIds) {
            http.post()
                    .uri("/playlistItems?part=snippet")
                    .headers(h -> h.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("snippet", Map.of(
                            "playlistId", playlistId,
                            "resourceId", Map.of("kind", "youtube#video", "videoId", videoId))))
                    .retrieve()
                    .toBodilessEntity();
        }
    }

    /** One videos.list call per 50 ids (1 unit each), not one per video. */
    private Map<String, Long> durations(String token, List<String> videoIds) {
        Map<String, Long> out = new HashMap<>();
        for (int i = 0; i < videoIds.size(); i += PAGE_SIZE) {
            String ids = String.join(",", videoIds.subList(i, Math.min(i + PAGE_SIZE, videoIds.size())));
            JsonNode body = http.get()
                    .uri(b -> b.path("/videos").queryParam("part", "contentDetails").queryParam("id", ids).build())
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve()
                    .body(JsonNode.class);
            body.path("items").forEach(v -> out.put(v.path("id").asText(),
                    parseDuration(v.path("contentDetails").path("duration").asText(""))));
        }
        return out;
    }

    private List<JsonNode> paged(String token, String firstPath) {
        List<JsonNode> all = new ArrayList<>();
        String pageToken = null;
        do {
            String path = pageToken == null ? firstPath : firstPath + "&pageToken=" + pageToken;
            JsonNode page = http.get().uri(path).headers(h -> h.setBearerAuth(token)).retrieve().body(JsonNode.class);
            if (page == null) {
                break;
            }
            page.path("items").forEach(all::add);
            pageToken = page.path("nextPageToken").asText(null);
        } while (pageToken != null);
        return all;
    }

    /**
     * Infers artist and title. "Artist - Title (Official Video)" splits on the dash; otherwise the
     * channel is the artist ("Sauti Sol - Topic", "SautiSolVEVO" → "Sauti Sol" / "SautiSol").
     */
    static NormalizedTrack toTrack(String videoId, String videoTitle, String channelTitle, long durationMs) {
        String[] parts = ARTIST_TITLE.split(videoTitle, 2);
        String artist;
        String title;
        if (parts.length == 2) {
            artist = parts[0].trim();
            title = parts[1].trim();
        } else {
            artist = CHANNEL_NOISE.matcher(channelTitle).replaceAll("").trim();
            title = videoTitle.trim();
        }
        return new NormalizedTrack(videoId, title, List.of(artist), null, durationMs, null);
    }

    static long parseDuration(String iso) {
        try {
            return Duration.parse(iso).toMillis();
        } catch (DateTimeParseException e) {
            return 0L; // unknown duration passes the matcher's duration filter
        }
    }

    private String token(String userId) {
        OAuth2AuthorizedClient client = clientManager.authorize(
                OAuth2AuthorizeRequest.withClientRegistrationId(REGISTRATION_ID).principal(userId).build());
        if (client == null) {
            throw new IllegalStateException("YouTube is not connected for user " + userId);
        }
        return client.getAccessToken().getTokenValue();
    }
}
