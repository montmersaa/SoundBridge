package com.soundbridge.transfer;

import com.soundbridge.matching.NormalizedTrack;

/** A possible target track offered for manual review; stored as JSON on the track row and returned as-is. */
public record TrackCandidate(String trackId, String title, String artists, String album, long durationMs, double score) {

    static TrackCandidate of(NormalizedTrack t, double score) {
        return new TrackCandidate(t.providerTrackId(), t.title(), TransferTrack.joinArtists(t.artists()),
                t.album(), t.durationMs(), score);
    }
}
