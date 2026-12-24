package com.soundbridge.transfer;

import com.soundbridge.transfer.TransferDtos.TrackLine;
import com.soundbridge.transfer.TransferDtos.TransferJobResponse;

import java.util.List;

/**
 * The end-of-transfer report: every track grouped by its current state. {@code unmatched} is the
 * brief's "logged into the transfer report" tier; {@code needsReview} is the manual resolution queue.
 */
public record TransferReport(
        TransferJobResponse job,
        List<TrackLine> matched,
        List<TrackLine> resolved,
        List<TrackLine> needsReview,
        List<TrackLine> unmatched,
        List<TrackLine> skipped) {

    static TransferReport of(TransferJob job, List<TransferTrack> tracks) {
        return new TransferReport(
                TransferJobResponse.of(job),
                lines(tracks, TransferTrack.Status.MATCHED),
                lines(tracks, TransferTrack.Status.RESOLVED),
                lines(tracks, TransferTrack.Status.NEEDS_REVIEW),
                lines(tracks, TransferTrack.Status.UNMATCHED),
                lines(tracks, TransferTrack.Status.SKIPPED));
    }

    private static List<TrackLine> lines(List<TransferTrack> tracks, TransferTrack.Status status) {
        return tracks.stream().filter(t -> t.getStatus() == status).map(TrackLine::of).toList();
    }
}
