package com.soundbridge.transfer;

import com.soundbridge.common.dto.Provider;
import com.soundbridge.matching.MatchResult;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Request and response shapes for the transfer API. Entities never go on the wire. */
public final class TransferDtos {

    private TransferDtos() {
    }

    public record CreateTransferRequest(
            @NotNull Provider sourceProvider,
            @NotBlank String sourcePlaylistId,
            @Size(max = 512) String sourcePlaylistName,
            @NotNull Provider targetProvider,
            @Size(max = 512) String targetPlaylistName) {
    }

    /** Either pick a target track ({@code targetTrackId}) or give up on this one ({@code skip = true}). */
    public record ResolveTrackRequest(String targetTrackId, boolean skip) {
    }

    public record TransferJobResponse(
            UUID id,
            Provider sourceProvider,
            String sourcePlaylistId,
            String sourcePlaylistName,
            Provider targetProvider,
            String targetPlaylistId,
            String targetPlaylistName,
            TransferJob.Status status,
            int totalTracks,
            int processedTracks,
            int matchedCount,
            int reviewCount,
            int unmatchedCount,
            String errorMessage,
            Instant createdAt,
            Instant startedAt,
            Instant finishedAt) {

        static TransferJobResponse of(TransferJob j) {
            return new TransferJobResponse(j.getId(), j.getSourceProvider(), j.getSourcePlaylistId(),
                    j.getSourcePlaylistName(), j.getTargetProvider(), j.getTargetPlaylistId(),
                    j.getTargetPlaylistName(), j.getStatus(), j.getTotalTracks(), j.getProcessedTracks(),
                    j.getMatchedCount(), j.getReviewCount(), j.getUnmatchedCount(), j.getErrorMessage(),
                    j.getCreatedAt(), j.getStartedAt(), j.getFinishedAt());
        }
    }

    public record TrackLine(
            UUID id,
            int position,
            String sourceTitle,
            String sourceArtists,
            String sourceAlbum,
            long sourceDurationMs,
            String sourceIsrc,
            TransferTrack.Status status,
            MatchResult.Method method,
            double score,
            String targetTrackId,
            String targetTitle,
            String targetArtists,
            List<TrackCandidate> candidates) {

        static TrackLine of(TransferTrack t) {
            return new TrackLine(t.getId(), t.getPosition(), t.getSourceTitle(), t.getSourceArtists(),
                    t.getSourceAlbum(), t.getSourceDurationMs(), t.getSourceIsrc(), t.getStatus(), t.getMethod(),
                    t.getScore(), t.getTargetTrackId(), t.getTargetTitle(), t.getTargetArtists(),
                    t.getCandidates() == null ? List.of() : t.getCandidates());
        }
    }
}
