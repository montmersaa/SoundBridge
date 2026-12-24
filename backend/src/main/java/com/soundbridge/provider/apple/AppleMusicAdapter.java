package com.soundbridge.provider.apple;

import com.fasterxml.jackson.databind.JsonNode;
import com.soundbridge.auth.AppleDeveloperTokenService;
import com.soundbridge.auth.TokenVaultService;
import com.soundbridge.auth.UserProviderCredentialRepository;
import com.soundbridge.common.dto.PlaylistSummary;
import com.soundbridge.common.dto.Provider;
import com.soundbridge.matching.NormalizedTrack;
import com.soundbridge.provider.StreamingProviderAdapter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Apple Music API client. Every call sends the developer token as Bearer plus the user's
 * Music-User-Token (from MusicKit JS, stored encrypted). Library reads use /me/library; catalog
 * search and ISRC lookup need the user's storefront, which is fetched once and cached.
 * Target-side track ids are catalog song ids; source-side ids are library ids.
 */
@Component
public class AppleMusicAdapter implements StreamingProviderAdapter {

    private static final String BASE = "https://api.music.apple.com";
    private static final int LIBRARY_PAGE = 100;
    private static final int SEARCH_MAX = 25;
    private static final int ADD_BATCH = 100;

    private final RestClient http;
    private final AppleDeveloperTokenService developerTokens;
    private final UserProviderCredentialRepository credentials;
    private final TokenVaultService vault;
    private final Map<String, String> storefronts = new ConcurrentHashMap<>();

    public AppleMusicAdapter(RestClient.Builder builder, AppleDeveloperTokenService developerTokens,
                             UserProviderCredentialRepository credentials, TokenVaultService vault) {
        this.http = builder.baseUrl(BASE).build();
        this.developerTokens = developerTokens;
        this.credentials = credentials;
        this.vault = vault;
    }

    @Override
    public Provider provider() {
        return Provider.APPLE_MUSIC;
    }

    @Override
    public List<PlaylistSummary> getPlaylists(String userId) {
        // trackCount isn't on library playlist attributes; 0 means "unknown" until opened.
        return paged(userId, "/v1/me/library/playlists?limit=" + LIBRARY_PAGE).stream()
                .map(p -> new PlaylistSummary(
                        p.path("id").asText(),
                        p.path("attributes").path("name").asText(),
                        p.path("attributes").path("description").path("standard").asText(""),
                        0,
                        artworkUrl(p.path("attributes").path("artwork"))))
                .toList();
    }

    @Override
    public List<NormalizedTrack> getPlaylistTracks(String userId, String playlistId) {
        // include=catalog pulls in the catalog song, which is where the ISRC lives.
        return paged(userId, "/v1/me/library/playlists/" + playlistId + "/tracks?include=catalog&limit=" + LIBRARY_PAGE)
                .stream()
                .filter(s -> "library-songs".equals(s.path("type").asText()))
                .map(s -> {
                    JsonNode catalog = s.path("relationships").path("catalog").path("data").path(0);
                    String isrc = catalog.path("attributes").path("isrc").asText(null);
                    return toTrack(s.path("id").asText(), s.path("attributes"), isrc);
                })
                .toList();
    }

    @Override
    public List<NormalizedTrack> searchTracks(String userId, String query, int limit) {
        JsonNode body = http.get()
                .uri(b -> b.path("/v1/catalog/{sf}/search")
                        .queryParam("term", query)
                        .queryParam("types", "songs")
                        .queryParam("limit", Math.min(limit, SEARCH_MAX))
                        .build(storefront(userId)))
                .headers(auth(userId))
                .retrieve()
                .body(JsonNode.class);
        List<NormalizedTrack> tracks = new ArrayList<>();
        body.path("results").path("songs").path("data").forEach(s -> tracks.add(catalogTrack(s)));
        return tracks;
    }

    @Override
    public Optional<NormalizedTrack> findByIsrc(String userId, String isrc) {
        JsonNode body = http.get()
                .uri(b -> b.path("/v1/catalog/{sf}/songs").queryParam("filter[isrc]", isrc).build(storefront(userId)))
                .headers(auth(userId))
                .retrieve()
                .body(JsonNode.class);
        JsonNode first = body.path("data").path(0);
        return first.isMissingNode() ? Optional.empty() : Optional.of(catalogTrack(first));
    }

    @Override
    public String createPlaylist(String userId, String name, String description) {
        JsonNode created = http.post()
                .uri("/v1/me/library/playlists")
                .headers(auth(userId))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("attributes", Map.of("name", name, "description", description == null ? "" : description)))
                .retrieve()
                .body(JsonNode.class);
        return created.path("data").path(0).path("id").asText();
    }

    @Override
    public void addTracks(String userId, String playlistId, List<String> providerTrackIds) {
        for (int i = 0; i < providerTrackIds.size(); i += ADD_BATCH) {
            List<Map<String, String>> data = providerTrackIds.subList(i, Math.min(i + ADD_BATCH, providerTrackIds.size()))
                    .stream().map(id -> Map.of("id", id, "type", "songs")).toList();
            http.post()
                    .uri("/v1/me/library/playlists/{id}/tracks", playlistId)
                    .headers(auth(userId))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("data", data))
                    .retrieve()
                    .toBodilessEntity();
        }
    }

    /** Follows Apple's relative {@code next} links and returns every {@code data} element. */
    private List<JsonNode> paged(String userId, String firstPath) {
        List<JsonNode> all = new ArrayList<>();
        String path = firstPath;
        while (path != null) {
            JsonNode page = http.get().uri(path).headers(auth(userId)).retrieve().body(JsonNode.class);
            if (page == null) {
                break;
            }
            page.path("data").forEach(all::add);
            path = page.path("next").asText(null);
        }
        return all;
    }

    private String storefront(String userId) {
        return storefronts.computeIfAbsent(userId, id -> http.get()
                .uri("/v1/me/storefront")
                .headers(auth(id))
                .retrieve()
                .body(JsonNode.class)
                .path("data").path(0).path("id").asText("us"));
    }

    private Consumer<HttpHeaders> auth(String userId) {
        String developerToken = developerTokens.getDeveloperToken();
        String userToken = musicUserToken(userId);
        return h -> {
            h.setBearerAuth(developerToken);
            h.set("Music-User-Token", userToken);
        };
    }

    private String musicUserToken(String userId) {
        return credentials.findByUserIdAndProvider(userId, Provider.APPLE_MUSIC)
                .map(c -> vault.decrypt(c.getAccessToken()))
                .orElseThrow(() -> new IllegalStateException("Apple Music is not connected for user " + userId));
    }

    private static NormalizedTrack catalogTrack(JsonNode song) {
        return toTrack(song.path("id").asText(), song.path("attributes"), song.path("attributes").path("isrc").asText(null));
    }

    private static NormalizedTrack toTrack(String id, JsonNode a, String isrc) {
        return new NormalizedTrack(id, a.path("name").asText(), splitArtists(a.path("artistName").asText("")),
                a.path("albumName").asText(null), a.path("durationInMillis").asLong(), isrc);
    }

    /** Apple gives one string, e.g. "Sauti Sol, Nyashinski & Khaligraph Jones". */
    static List<String> splitArtists(String artistName) {
        return Arrays.stream(artistName.split(",\\s*|\\s+&\\s+")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    private static String artworkUrl(JsonNode artwork) {
        String url = artwork.path("url").asText(null);
        return url == null ? null : url.replace("{w}", "300").replace("{h}", "300");
    }
}
