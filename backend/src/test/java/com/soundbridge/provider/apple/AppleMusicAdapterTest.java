package com.soundbridge.provider.apple;

import com.soundbridge.auth.AppleDeveloperTokenService;
import com.soundbridge.auth.TokenVaultService;
import com.soundbridge.auth.UserProviderCredential;
import com.soundbridge.auth.UserProviderCredentialRepository;
import com.soundbridge.common.dto.Provider;
import com.soundbridge.matching.NormalizedTrack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AppleMusicAdapterTest {

    private MockRestServiceServer server;
    private AppleMusicAdapter adapter;
    private UserProviderCredentialRepository credentials;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();

        AppleDeveloperTokenService devTokens = mock(AppleDeveloperTokenService.class);
        when(devTokens.getDeveloperToken()).thenReturn("dev");
        credentials = mock(UserProviderCredentialRepository.class);
        when(credentials.findByUserIdAndProvider("u1", Provider.APPLE_MUSIC)).thenReturn(Optional.of(
                UserProviderCredential.builder().accessToken("enc").build()));
        TokenVaultService vault = mock(TokenVaultService.class);
        when(vault.decrypt("enc")).thenReturn("mut");

        adapter = new AppleMusicAdapter(builder, devTokens, credentials, vault);
    }

    @Test
    void readsPlaylistTracksAcrossPagesWithIsrcFromCatalog() {
        server.expect(requestTo("https://api.music.apple.com/v1/me/library/playlists/p.1/tracks?include=catalog&limit=100"))
                .andExpect(header("Authorization", "Bearer dev"))
                .andExpect(header("Music-User-Token", "mut"))
                .andRespond(withSuccess("""
                        {"next":"/v1/me/library/playlists/p.1/tracks?include=catalog&offset=100",
                         "data":[{"id":"i.1","type":"library-songs",
                           "attributes":{"name":"Melanin","artistName":"Sauti Sol & Patoranking","albumName":"Afrikan Sauce","durationInMillis":214000},
                           "relationships":{"catalog":{"data":[{"id":"111","attributes":{"isrc":"KEA011800001"}}]}}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.music.apple.com/v1/me/library/playlists/p.1/tracks?include=catalog&offset=100"))
                .andRespond(withSuccess("""
                        {"data":[{"id":"i.2","type":"library-songs",
                           "attributes":{"name":"Uploaded Demo","artistName":"Me","durationInMillis":1000}}]}
                        """, MediaType.APPLICATION_JSON));

        List<NormalizedTrack> tracks = adapter.getPlaylistTracks("u1", "p.1");

        assertThat(tracks).hasSize(2);
        assertThat(tracks.get(0).artists()).containsExactly("Sauti Sol", "Patoranking");
        assertThat(tracks.get(0).isrc()).isEqualTo("KEA011800001");
        assertThat(tracks.get(1).isrc()).isNull(); // uploaded, no catalog match
        server.verify();
    }

    @Test
    void isrcLookupUsesCachedStorefront() {
        server.expect(requestTo("https://api.music.apple.com/v1/me/storefront"))
                .andRespond(withSuccess("{\"data\":[{\"id\":\"ke\"}]}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.music.apple.com/v1/catalog/ke/songs?filter%5Bisrc%5D=KEA011800001"))
                .andRespond(withSuccess("""
                        {"data":[{"id":"111","attributes":{"name":"Melanin","artistName":"Sauti Sol","durationInMillis":214000,"isrc":"KEA011800001"}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.music.apple.com/v1/catalog/ke/songs?filter%5Bisrc%5D=NOPE"))
                .andRespond(withSuccess("{\"data\":[]}", MediaType.APPLICATION_JSON));

        assertThat(adapter.findByIsrc("u1", "KEA011800001")).map(NormalizedTrack::providerTrackId).contains("111");
        assertThat(adapter.findByIsrc("u1", "NOPE")).isEmpty(); // second call: no second storefront request
        server.verify();
    }

    @Test
    void addTracksSendsCatalogSongIds() {
        server.expect(requestTo("https://api.music.apple.com/v1/me/library/playlists/p.new/tracks"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.data[0].id").value("111"))
                .andExpect(jsonPath("$.data[0].type").value("songs"))
                .andRespond(withSuccess());

        adapter.addTracks("u1", "p.new", List.of("111"));
        server.verify();
    }

    @Test
    void notConnectedFailsClearly() {
        when(credentials.findByUserIdAndProvider("u2", Provider.APPLE_MUSIC)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adapter.getPlaylists("u2"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Apple Music is not connected");
    }

    @Test
    void splitsAppleArtistStrings() {
        assertThat(AppleMusicAdapter.splitArtists("A, B & C")).containsExactly("A", "B", "C");
        assertThat(AppleMusicAdapter.splitArtists("Simon & Garfunkel")).containsExactly("Simon", "Garfunkel");
        assertThat(AppleMusicAdapter.splitArtists("")).isEmpty();
    }
}
