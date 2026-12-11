package com.soundbridge.provider.spotify;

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

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Spotify Web API client, written against the post-February-2026 API:
 * playlist contents live under {@code /playlists/{id}/items}, playlist objects expose
 * {@code items} (not {@code tracks}), each entry holds its track under {@code item},
 * and search returns at most 10 results per call.
 */
@Component
public class SpotifyAdapter implements StreamingProviderAdapter {

    private static final String REGISTRATION_ID = "spotify";
    private static final int PAGE_SIZE = 50;
    private static final int SEARCH_MAX = 10;
    private static final int ADD_BATCH = 100;

    private final RestClient http;
    private final OAuth2AuthorizedClientManager clientManager;

    public SpotifyAdapter(RestClient.Builder builder, OAuth2AuthorizedClientManager clientManager) {
        this.http = builder.baseUrl("https://api.spotify.com/v1").build();
        this.clientManager = clientManager;
    }

    @Override
    public Provider provider() {
        return Provider.SPOTIFY;
    }

    @Override
    public List<PlaylistSummary> getPlaylists(String userId) {
        String token = token(userId);
        return pagedItems(token, "/me/playlists?limit=" + PAGE_SIZE).stream()
                .map(p -> new PlaylistSummary(
                        p.path("id").asText(),
                        p.path("name").asText(),
                        p.path("description").asText(""),
                        p.path("items").path("total").asInt(),
                        p.path("images").path(0).path("url").asText(null)))
                .toList();
    }

    @Override
    public List<NormalizedTrack> getPlaylistTracks(String userId, String playlistId) {
        String token = token(userId);
        return pagedItems(token, "/playlists/" + playlistId + "/items?limit=" + PAGE_SIZE).stream()
                .map(entry -> entry.path("item"))
                // entries can be null (removed), local files, or podcast episodes: keep catalog tracks only
                .filter(item -> "track".equals(item.path("type").asText()) && !item.path("is_local").asBoolean())
                .map(SpotifyAdapter::toTrack)
                .toList();
    }

    @Override
    public List<NormalizedTrack> searchTracks(String userId, String query, int limit) {
        JsonNode body = http.get()
                .uri(b -> b.path("/search")
                        .queryParam("q", query)
                        .queryParam("type", "track")
                        .queryParam("limit", Math.min(limit, SEARCH_MAX))
                        .build())
                .headers(h -> h.setBearerAuth(token(userId)))
                .retrieve()
                .body(JsonNode.class);
        List<NormalizedTrack> tracks = new ArrayList<>();
        body.path("tracks").path("items").forEach(t -> tracks.add(toTrack(t)));
        return tracks;
    }

    @Override
    public Optional<NormalizedTrack> findByIsrc(String userId, String isrc) {
        // TODO verify against a live account: the isrc: filter is not mentioned in the 2026 changelogs.
        return searchTracks(userId, "isrc:" + isrc, 1).stream().findFirst();
    }

    @Override
    public String createPlaylist(String userId, String name, String description) {
        JsonNode created = http.post()
                .uri("/me/playlists")
                .headers(h -> h.setBearerAuth(token(userId)))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("name", name, "description", description == null ? "" : description, "public", false))
                .retrieve()
                .body(JsonNode.class);
        return created.path("id").asText();
    }

    @Override
    public void addTracks(String userId, String playlistId, List<String> providerTrackIds) {
        String token = token(userId);
        for (int i = 0; i < providerTrackIds.size(); i += ADD_BATCH) {
            List<String> uris = providerTrackIds.subList(i, Math.min(i + ADD_BATCH, providerTrackIds.size()))
                    .stream().map(id -> "spotify:track:" + id).toList();
            // TODO verify body field: "uris" is what the removed /tracks endpoint took.
            http.post()
                    .uri("/playlists/{id}/items", playlistId)
                    .headers(h -> h.setBearerAuth(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("uris", uris))
                    .retrieve()
                    .toBodilessEntity();
        }
    }

    /** Follows Spotify's {@code next} links and returns every element of every page's {@code items}. */
    private List<JsonNode> pagedItems(String token, String firstPath) {
        List<JsonNode> all = new ArrayList<>();
        JsonNode page = http.get().uri(firstPath)
                .headers(h -> h.setBearerAuth(token))
                .retrieve().body(JsonNode.class);
        while (page != null) {
            page.path("items").forEach(all::add);
            String next = page.path("next").asText(null);
            page = next == null ? null : http.get().uri(URI.create(next)) // already encoded; don't re-template
                    .headers(h -> h.setBearerAuth(token))
                    .retrieve().body(JsonNode.class);
        }
        return all;
    }

    private static NormalizedTrack toTrack(JsonNode t) {
        List<String> artists = new ArrayList<>();
        t.path("artists").forEach(a -> artists.add(a.path("name").asText()));
        return new NormalizedTrack(
                t.path("id").asText(),
                t.path("name").asText(),
                artists,
                t.path("album").path("name").asText(null),
                t.path("duration_ms").asLong(),
                t.path("external_ids").path("isrc").asText(null));
    }

    /** A valid access token for the user, refreshed and re-saved if it had expired. */
    private String token(String userId) {
        OAuth2AuthorizedClient client = clientManager.authorize(
                OAuth2AuthorizeRequest.withClientRegistrationId(REGISTRATION_ID).principal(userId).build());
        if (client == null) {
            throw new IllegalStateException("Spotify is not connected for user " + userId);
        }
        return client.getAccessToken().getTokenValue();
    }
}
