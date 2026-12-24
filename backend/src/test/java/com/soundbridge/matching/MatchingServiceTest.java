package com.soundbridge.matching;

import com.soundbridge.provider.StreamingProviderAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MatchingServiceTest {

    private static final String USER = "u1";

    private StreamingProviderAdapter target;
    private MatchingService service;

    @BeforeEach
    void setUp() {
        target = mock(StreamingProviderAdapter.class);
        service = new MatchingService(0.85, 0.02, 3000, 5);
    }

    private static NormalizedTrack track(String id, String title, String artist, long durationMs, String isrc) {
        return new NormalizedTrack(id, title, List.of(artist), "album", durationMs, isrc);
    }

    @Test
    void isrcHitWinsWithoutSearching() {
        NormalizedTrack source = track("s1", "Shabang", "Artist", 200_000, "USUG12604765");
        NormalizedTrack hit = track("t1", "Shabang", "Artist", 200_000, "USUG12604765");
        when(target.findByIsrc(USER, "USUG12604765")).thenReturn(Optional.of(hit));

        MatchResult result = service.match(USER, source, target);

        assertThat(result.status()).isEqualTo(MatchResult.Status.MATCHED);
        assertThat(result.method()).isEqualTo(MatchResult.Method.ISRC);
        assertThat(result.match()).isSameAs(hit);
        verify(target, never()).searchTracks(anyString(), anyString(), anyInt());
    }

    @Test
    void fuzzyMatchesThroughEditionAndFeaturingNoise() {
        NormalizedTrack source = track("yt1", "Here Comes the Sun (Remastered 2009) [Official Video]", "The Beatles - Topic", 185_000, null);
        NormalizedTrack hit = track("t1", "Here Comes The Sun - Remastered 2009", "The Beatles", 185_733, "GBAYE0601690");
        NormalizedTrack other = track("t2", "Here Comes the Rain Again", "Eurythmics", 186_000, "X");
        when(target.searchTracks(eq(USER), anyString(), eq(5))).thenReturn(List.of(other, hit));

        MatchResult result = service.match(USER, source, target);

        assertThat(result.status()).isEqualTo(MatchResult.Status.MATCHED);
        assertThat(result.method()).isEqualTo(MatchResult.Method.FUZZY);
        assertThat(result.match()).isSameAs(hit);
        verify(target, never()).findByIsrc(anyString(), anyString());
    }

    @Test
    void isrcMissFallsBackToSearch() {
        NormalizedTrack source = track("s1", "Song", "Artist", 200_000, "ISRC1");
        NormalizedTrack hit = track("t1", "Song", "Artist", 200_000, null);
        when(target.findByIsrc(USER, "ISRC1")).thenReturn(Optional.empty());
        when(target.searchTracks(eq(USER), anyString(), eq(5))).thenReturn(List.of(hit));

        assertThat(service.match(USER, source, target).method()).isEqualTo(MatchResult.Method.FUZZY);
    }

    @Test
    void noSearchResultsIsUnmatched() {
        NormalizedTrack source = track("s1", "Obscure Demo", "Nobody", 200_000, null);
        when(target.searchTracks(eq(USER), anyString(), eq(5))).thenReturn(List.of());

        MatchResult result = service.match(USER, source, target);

        assertThat(result.status()).isEqualTo(MatchResult.Status.UNMATCHED);
        assertThat(result.match()).isNull();
    }

    @Test
    void durationToleranceIsInclusiveAtThreeSeconds() {
        NormalizedTrack source = track("s1", "Song", "Artist", 200_000, null);
        NormalizedTrack atEdge = track("t1", "Song", "Artist", 203_000, null);
        NormalizedTrack past = track("t2", "Song", "Artist", 203_001, null);

        when(target.searchTracks(eq(USER), anyString(), eq(5))).thenReturn(List.of(atEdge));
        assertThat(service.match(USER, source, target).status()).isEqualTo(MatchResult.Status.MATCHED);

        when(target.searchTracks(eq(USER), anyString(), eq(5))).thenReturn(List.of(past));
        assertThat(service.match(USER, source, target).status()).isEqualTo(MatchResult.Status.UNMATCHED);
    }

    @Test
    void lowSimilarityGoesToReviewWithCandidates() {
        NormalizedTrack source = track("s1", "Midnight City", "M83", 240_000, null);
        NormalizedTrack weak = track("t1", "Midnight Train", "Gladys Knight", 240_000, null);
        when(target.searchTracks(eq(USER), anyString(), eq(5))).thenReturn(List.of(weak));

        MatchResult result = service.match(USER, source, target);

        assertThat(result.status()).isEqualTo(MatchResult.Status.NEEDS_REVIEW);
        assertThat(result.score()).isLessThan(0.85);
        assertThat(result.candidates()).extracting(MatchResult.Candidate::track).containsExactly(weak);
    }

    @Test
    void nearTieAtTopGoesToReviewEvenAboveThreshold() {
        NormalizedTrack source = track("s1", "Song", "Artist", 200_000, null);
        NormalizedTrack a = track("t1", "Song", "Artist", 200_000, null);
        NormalizedTrack b = track("t2", "Song", "Artist", 201_000, null); // same metadata, e.g. single vs album cut
        when(target.searchTracks(eq(USER), anyString(), eq(5))).thenReturn(List.of(a, b));

        MatchResult result = service.match(USER, source, target);

        assertThat(result.status()).isEqualTo(MatchResult.Status.NEEDS_REVIEW);
        assertThat(result.candidates()).hasSize(2);
    }

    @Test
    void normalizerStripsNoise() {
        assertThat(TrackNormalizer.title("Señorita (feat. Someone) - Radio Edit")).isEqualTo("senorita");
        assertThat(TrackNormalizer.title("Song ft. Other")).isEqualTo("song");
        assertThat(TrackNormalizer.artist("Sauti Sol - Topic")).isEqualTo("sauti sol");
        assertThat(TrackNormalizer.title(null)).isEmpty();
    }
}
