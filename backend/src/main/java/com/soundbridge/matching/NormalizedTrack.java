package com.soundbridge.matching;

import java.util.List;

/**
 * A track as read from any provider, in one shape the matching engine can compare.
 *
 * @param providerTrackId the provider's own id (used to add the track to a playlist there)
 * @param isrc            International Standard Recording Code; null when the provider doesn't expose it (YouTube)
 */
public record NormalizedTrack(
        String providerTrackId,
        String title,
        List<String> artists,
        String album,
        long durationMs,
        String isrc) {
}
