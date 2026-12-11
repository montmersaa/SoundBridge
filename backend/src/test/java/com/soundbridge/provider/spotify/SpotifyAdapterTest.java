package com.soundbridge.provider.spotify;

import com.soundbridge.matching.NormalizedTrack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SpotifyAdapterTest {

    private MockRestServiceServer server;
    private SpotifyAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();

        OAuth2AuthorizedClient client = mock(OAuth2AuthorizedClient.class);
        when(client.getAccessToken()).thenReturn(new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, "tok", Instant.now(), Instant.now().plusSeconds(3600)));
        OAuth2AuthorizedClientManager manager = mock(OAuth2AuthorizedClientManager.class);
        when(manager.authorize(any())).thenReturn(client);

        adapter = new SpotifyAdapter(builder, manager);
    }

    @Test
    void readsPlaylistItemsAcrossPagesAndSkipsNonTracks() {
        server.expect(requestTo("https://api.spotify.com/v1/playlists/p1/items?limit=50"))
                .andExpect(header("Authorization", "Bearer tok"))
                .andRespond(withSuccess("""
                        {"items":[
                          {"item":{"type":"track","id":"t1","name":"Song A","duration_ms":1000,
                                   "artists":[{"name":"X"},{"name":"Y"}],"album":{"name":"Alb"},
                                   "external_ids":{"isrc":"US123"}}},
                          {"item":null},
                          {"item":{"type":"episode","id":"e1","name":"Podcast"}},
                          {"item":{"type":"track","is_local":true,"id":null,"name":"local.mp3"}}
                         ],
                         "next":"https://api.spotify.com/v1/playlists/p1/items?offset=50&limit=50"}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.spotify.com/v1/playlists/p1/items?offset=50&limit=50"))
                .andRespond(withSuccess("""
                        {"items":[{"item":{"type":"track","id":"t2","name":"Song B","duration_ms":2000,
                                           "artists":[],"album":{"name":"Alb2"}}}],
                         "next":null}
                        """, MediaType.APPLICATION_JSON));

        List<NormalizedTrack> tracks = adapter.getPlaylistTracks("user-1", "p1");

        assertThat(tracks).containsExactly(
                new NormalizedTrack("t1", "Song A", List.of("X", "Y"), "Alb", 1000, "US123"),
                new NormalizedTrack("t2", "Song B", List.of(), "Alb2", 2000, null));
        server.verify();
    }

    @Test
    void addsTracksInBatchesOf100() {
        List<String> ids = java.util.stream.IntStream.range(0, 150).mapToObj(i -> "id" + i).toList();
        server.expect(requestTo("https://api.spotify.com/v1/playlists/p1/items"))
                .andExpect(method(org.springframework.http.HttpMethod.POST))
                .andExpect(jsonPath("$.uris.length()").value(100))
                .andExpect(jsonPath("$.uris[0]").value("spotify:track:id0"))
                .andRespond(withSuccess());
        server.expect(requestTo("https://api.spotify.com/v1/playlists/p1/items"))
                .andExpect(jsonPath("$.uris.length()").value(50))
                .andRespond(withSuccess());

        adapter.addTracks("user-1", "p1", ids);

        server.verify();
    }
}
