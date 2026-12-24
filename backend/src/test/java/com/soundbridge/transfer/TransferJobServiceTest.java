package com.soundbridge.transfer;

import com.soundbridge.common.dto.Provider;
import com.soundbridge.matching.MatchResult;
import com.soundbridge.provider.ProviderRegistry;
import com.soundbridge.provider.StreamingProviderAdapter;
import com.soundbridge.transfer.TransferDtos.CreateTransferRequest;
import com.soundbridge.transfer.TransferDtos.ResolveTrackRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TransferJobServiceTest {

    private static final String USER = "u1";

    private TransferJobRepository jobs;
    private TransferTrackRepository tracks;
    private StreamingProviderAdapter spotify;
    private TransferRunner runner;
    private TransferJobService service;

    @BeforeEach
    void setUp() {
        jobs = mock(TransferJobRepository.class);
        tracks = mock(TransferTrackRepository.class);
        spotify = mock(StreamingProviderAdapter.class);
        when(spotify.provider()).thenReturn(Provider.SPOTIFY);
        runner = mock(TransferRunner.class);
        service = new TransferJobService(jobs, tracks, new ProviderRegistry(List.of(spotify)), runner);
        when(jobs.save(any())).thenAnswer(inv -> {
            TransferJob j = inv.getArgument(0);
            if (j.getId() == null) {
                j.setId(UUID.randomUUID());
            }
            return j;
        });
        when(tracks.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void createSavesThenStartsRunnerAndDefaultsPlaylistName() {
        var response = service.create(USER,
                new CreateTransferRequest(Provider.SPOTIFY, "pl1", "Chill", Provider.SPOTIFY, null));

        assertThat(response.status()).isEqualTo(TransferJob.Status.PENDING);
        assertThat(response.targetPlaylistName()).isEqualTo("Chill");
        verify(runner).runAsync(response.id());
    }

    @Test
    void createRejectsProviderWithoutAdapter() {
        assertThatThrownBy(() -> service.create(USER,
                new CreateTransferRequest(Provider.SPOTIFY, "pl1", null, Provider.YOUTUBE_MUSIC, null)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        verifyNoInteractions(runner);
    }

    @Test
    void someoneElsesJobIsNotFound() {
        UUID id = UUID.randomUUID();
        when(jobs.findByIdAndUserId(id, USER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.report(USER, id))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void resolveAddsChosenCandidateToTargetPlaylist() {
        TransferJob job = jobWithPlaylist("pl-new");
        TransferTrack track = track(job, TransferTrack.Status.NEEDS_REVIEW);

        var line = service.resolve(USER, job.getId(), track.getId(), new ResolveTrackRequest("cand-1", false));

        verify(spotify).addTracks(USER, "pl-new", List.of("cand-1"));
        assertThat(line.status()).isEqualTo(TransferTrack.Status.RESOLVED);
        assertThat(line.targetTitle()).isEqualTo("Candidate");
    }

    @Test
    void resolvingAnAlreadyMatchedTrackConflictsAndCallsNothing() {
        TransferJob job = jobWithPlaylist("pl-new");
        TransferTrack track = track(job, TransferTrack.Status.MATCHED);

        assertThatThrownBy(() -> service.resolve(USER, job.getId(), track.getId(), new ResolveTrackRequest("x", false)))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(spotify, never()).addTracks(any(), any(), any());
    }

    @Test
    void skipNeedsNoTargetPlaylist() {
        TransferJob job = jobWithPlaylist(null);
        TransferTrack track = track(job, TransferTrack.Status.UNMATCHED);

        var line = service.resolve(USER, job.getId(), track.getId(), new ResolveTrackRequest(null, true));

        assertThat(line.status()).isEqualTo(TransferTrack.Status.SKIPPED);
        verifyNoInteractions(runner);
        verify(spotify, never()).addTracks(any(), any(), any());
    }

    private TransferJob jobWithPlaylist(String playlistId) {
        TransferJob job = new TransferJob();
        job.setId(UUID.randomUUID());
        job.setUserId(USER);
        job.setTargetProvider(Provider.SPOTIFY);
        job.setTargetPlaylistId(playlistId);
        when(jobs.findByIdAndUserId(job.getId(), USER)).thenReturn(Optional.of(job));
        return job;
    }

    private TransferTrack track(TransferJob job, TransferTrack.Status status) {
        TransferTrack track = new TransferTrack();
        track.setId(UUID.randomUUID());
        track.setJobId(job.getId());
        track.setStatus(status);
        track.setMethod(MatchResult.Method.FUZZY);
        track.setCandidates(List.of(new TrackCandidate("cand-1", "Candidate", "Artist", "Album", 200_000, 0.8)));
        when(tracks.findByIdAndJobId(track.getId(), job.getId())).thenReturn(Optional.of(track));
        return track;
    }
}
