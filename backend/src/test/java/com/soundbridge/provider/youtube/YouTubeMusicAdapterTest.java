package com.soundbridge.provider.youtube;

import com.soundbridge.matching.NormalizedTrack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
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
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class YouTubeMusicAdapterTest {

    private MockRestServiceServer server;
    private YouTubeMusicAdapter adapter;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();

        OAuth2AuthorizedClient client = mock(OAuth2AuthorizedClient.class);
        when(client.getAccessToken()).thenReturn(new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER, "tok", Instant.now(), Instant.now().plusSeconds(3600)));
        OAuth2AuthorizedClientManager manager = mock(OAuth2AuthorizedClientManager.class);
        when(manager.authorize(any())).thenReturn(client);

        adapter = new YouTubeMusicAdapter(builder, manager);
    }

    @Test
    void playlistTracksGetDurationsInOneBatchAndSkipDeletedVideos() {
        server.expect(requestTo("https://www.googleapis.com/youtube/v3/playlistItems?part=snippet,contentDetails&maxResults=50&playlistId=PL1"))
                .andExpect(header("Authorization", "Bearer tok"))
                .andRespond(withSuccess("""
                        {"items":[
                          {"snippet":{"title":"Sauti Sol - Melanin (Official Video)","videoOwnerChannelTitle":"Sauti Sol"},"contentDetails":{"videoId":"v1"}},
                          {"snippet":{"title":"Suzanna","videoOwnerChannelTitle":"Sauti Sol - Topic"},"contentDetails":{"videoId":"v2"}},
                          {"snippet":{"title":"Deleted video"},"contentDetails":{"videoId":"v3"}}
                        ]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://www.googleapis.com/youtube/v3/videos?part=contentDetails&id=v1,v2,v3"))
                .andRespond(withSuccess("""
                        {"items":[{"id":"v1","contentDetails":{"duration":"PT3M34S"}},{"id":"v2","contentDetails":{"duration":"PT4M1S"}}]}
                        """, MediaType.APPLICATION_JSON));

        List<NormalizedTrack> tracks = adapter.getPlaylistTracks("u1", "PL1");

        assertThat(tracks).extracting(NormalizedTrack::providerTrackId).containsExactly("v1", "v2");
        assertThat(tracks.get(0).title()).isEqualTo("Melanin (Official Video)");
        assertThat(tracks.get(0).artists()).containsExactly("Sauti Sol");
        assertThat(tracks.get(0).durationMs()).isEqualTo(214_000);
        assertThat(tracks.get(1).artists()).containsExactly("Sauti Sol"); // from "- Topic" channel
        assertThat(tracks.get(0).isrc()).isNull();
        server.verify();
    }

    @Test
    void isrcLookupIsAlwaysEmptyAndCallsNothing() {
        assertThat(adapter.findByIsrc("u1", "KEA011800001")).isEmpty();
        server.verify();
    }

    @Test
    void addTracksInsertsOneVideoPerCall() {
        server.expect(times(2), requestTo("https://www.googleapis.com/youtube/v3/playlistItems?part=snippet"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.snippet.playlistId").value("PLnew"))
                .andRespond(withSuccess());

        adapter.addTracks("u1", "PLnew", List.of("v1", "v2"));
        server.verify();
    }

    @Test
    void titleAndDurationParsingBoundaries() {
        assertThat(YouTubeMusicAdapter.toTrack("v", "Song Only", "ArtistVEVO", 0).artists()).containsExactly("Artist");
        assertThat(YouTubeMusicAdapter.toTrack("v", "A – B – C", "ch", 0).title()).isEqualTo("B – C"); // split once
        assertThat(YouTubeMusicAdapter.parseDuration("P0D")).isZero(); // live stream
        assertThat(YouTubeMusicAdapter.parseDuration("garbage")).isZero();
    }
}
