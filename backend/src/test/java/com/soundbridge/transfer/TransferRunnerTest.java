package com.soundbridge.transfer;

import com.soundbridge.common.dto.Provider;
import com.soundbridge.matching.MatchResult;
import com.soundbridge.matching.MatchingService;
import com.soundbridge.matching.NormalizedTrack;
import com.soundbridge.notification.NotificationService;
import com.soundbridge.provider.ProviderRegistry;
import com.soundbridge.provider.StreamingProviderAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class TransferRunnerTest {

    private static final String USER = "u1";

    private TransferJobRepository jobs;
    private TransferTrackRepository tracks;
    private StreamingProviderAdapter source;
    private StreamingProviderAdapter target;
    private MatchingService matching;
    private NotificationService notifications;
    private TransferRunner runner;
    private TransferJob job;
    private final List<TransferTrack> savedTracks = new ArrayList<>();

    @BeforeEach
    void setUp() {
        jobs = mock(TransferJobRepository.class);
        tracks = mock(TransferTrackRepository.class);
        source = mock(StreamingProviderAdapter.class);
        target = mock(StreamingProviderAdapter.class);
        when(source.provider()).thenReturn(Provider.SPOTIFY);
        when(target.provider()).thenReturn(Provider.APPLE_MUSIC);
        matching = mock(MatchingService.class);
        notifications = mock(NotificationService.class);
        runner = new TransferRunner(jobs, tracks, new ProviderRegistry(List.of(source, target)), matching, notifications);

        job = new TransferJob();
        job.setId(UUID.randomUUID());
        job.setUserId(USER);
        job.setSourceProvider(Provider.SPOTIFY);
        job.setSourcePlaylistId("pl-src");
        job.setTargetProvider(Provider.APPLE_MUSIC);
        job.setTargetPlaylistName("Road trip");
        when(jobs.findById(job.getId())).thenReturn(Optional.of(job));
        when(jobs.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(tracks.saveAll(anyList())).thenAnswer(inv -> {
            savedTracks.addAll(inv.getArgument(0));
            return inv.getArgument(0);
        });
    }

    private static NormalizedTrack t(String id) {
        return new NormalizedTrack(id, "Title " + id, List.of("Artist"), "Album", 200_000, null);
    }

    @Test
    void matchesCreatesPlaylistAndAddsOnlyMatchedTracks() {
        NormalizedTrack a = t("a"), b = t("b"), c = t("c");
        when(source.getPlaylistTracks(USER, "pl-src")).thenReturn(List.of(a, b, c));
        when(matching.match(USER, a, target)).thenReturn(new MatchResult(a, MatchResult.Status.MATCHED,
                MatchResult.Method.ISRC, t("A"), 1.0, List.of()));
        when(matching.match(USER, b, target)).thenReturn(new MatchResult(b, MatchResult.Status.NEEDS_REVIEW,
                MatchResult.Method.FUZZY, null, 0.7, List.of(new MatchResult.Candidate(t("B?"), 0.7))));
        when(matching.match(USER, c, target)).thenReturn(new MatchResult(c, MatchResult.Status.UNMATCHED,
                MatchResult.Method.NONE, null, 0.0, List.of()));
        when(target.createPlaylist(eq(USER), eq("Road trip"), anyString())).thenReturn("pl-new");

        runner.run(job.getId());

        verify(target).addTracks(USER, "pl-new", List.of("A"));
        assertThat(job.getStatus()).isEqualTo(TransferJob.Status.COMPLETED);
        assertThat(job.getTargetPlaylistId()).isEqualTo("pl-new");
        assertThat(job.getTotalTracks()).isEqualTo(3);
        assertThat(job.getProcessedTracks()).isEqualTo(3);
        assertThat(job.getMatchedCount()).isEqualTo(1);
        assertThat(job.getReviewCount()).isEqualTo(1);
        assertThat(job.getUnmatchedCount()).isEqualTo(1);
        assertThat(savedTracks).extracting(TransferTrack::getStatus).containsExactly(
                TransferTrack.Status.MATCHED, TransferTrack.Status.NEEDS_REVIEW, TransferTrack.Status.UNMATCHED);
        assertThat(savedTracks.get(1).getCandidates()).extracting(TrackCandidate::trackId).containsExactly("B?");

        ArgumentCaptor<Object> pushed = ArgumentCaptor.forClass(Object.class);
        verify(notifications, times(5)).sendToUser(eq(USER), eq(NotificationService.TRANSFERS_QUEUE), pushed.capture());
        assertThat(((TransferDtos.TransferJobResponse) pushed.getValue()).status()).isEqualTo(TransferJob.Status.COMPLETED);
    }

    @Test
    void providerFailureMarksJobFailedWithMessage() {
        when(source.getPlaylistTracks(USER, "pl-src")).thenThrow(new IllegalStateException("Spotify is not connected"));

        runner.run(job.getId());

        assertThat(job.getStatus()).isEqualTo(TransferJob.Status.FAILED);
        assertThat(job.getErrorMessage()).isEqualTo("Spotify is not connected");
        assertThat(job.getFinishedAt()).isNotNull();
        verify(target, never()).createPlaylist(any(), any(), any());
        verify(notifications).sendToUser(eq(USER), any(), any()); // the failure is pushed too
    }

    @Test
    void providerHttpErrorBodyIsNotShownToTheUser() {
        when(source.getPlaylistTracks(USER, "pl-src")).thenThrow(HttpClientErrorException.create(
                HttpStatus.FORBIDDEN, "Forbidden", HttpHeaders.EMPTY, "{\"secret\":\"internal detail\"}".getBytes(), null));

        runner.run(job.getId());

        assertThat(job.getErrorMessage()).isEqualTo("The music service returned an error (403).");
    }

    @Test
    void emptySourcePlaylistCompletesWithoutCreatingAnything() {
        when(source.getPlaylistTracks(USER, "pl-src")).thenReturn(List.of());

        runner.run(job.getId());

        assertThat(job.getStatus()).isEqualTo(TransferJob.Status.COMPLETED);
        verify(target, never()).createPlaylist(any(), any(), any());
        verify(target, never()).addTracks(any(), any(), anyList());
    }

    @Test
    void trackRowsAreWrittenInBatchesNotOneByOne() {
        List<NormalizedTrack> many = new ArrayList<>();
        for (int i = 0; i < TransferRunner.FLUSH_EVERY + 1; i++) {
            many.add(t("t" + i));
        }
        when(source.getPlaylistTracks(USER, "pl-src")).thenReturn(many);
        when(matching.match(eq(USER), any(), eq(target))).thenAnswer(inv -> new MatchResult(
                inv.getArgument(1), MatchResult.Status.UNMATCHED, MatchResult.Method.NONE, null, 0, List.of()));
        when(target.createPlaylist(any(), any(), any())).thenReturn("pl-new");

        runner.run(job.getId());

        verify(tracks, times(2)).saveAll(anyList()); // one full batch of 25, then the remaining 1
        assertThat(savedTracks).hasSize(TransferRunner.FLUSH_EVERY + 1);
        verify(target, never()).addTracks(any(), any(), anyList()); // nothing matched
    }

    @Test
    void jobThatAlreadyStartedIsNotRunTwice() {
        job.setStatus(TransferJob.Status.RUNNING);

        runner.run(job.getId());

        verify(source, never()).getPlaylistTracks(any(), any());
        verifyNoInteractions(matching);
        verify(jobs, never()).save(any());
    }
}
