package com.soundbridge.provider;

import com.soundbridge.common.dto.PlaylistSummary;
import com.soundbridge.common.dto.Provider;
import com.soundbridge.matching.NormalizedTrack;

import java.util.List;
import java.util.Optional;

/**
 * One implementation per streaming service. Every call acts on behalf of a SoundBridge user,
 * whose linked credentials the adapter looks up (and refreshes) itself, so adapters work both
 * in HTTP requests and in background transfer jobs.
 */
public interface StreamingProviderAdapter {

    Provider provider();

    List<PlaylistSummary> getPlaylists(String userId);

    List<NormalizedTrack> getPlaylistTracks(String userId, String playlistId);

    /** Free-text track search; providers may return fewer than {@code limit} results. */
    List<NormalizedTrack> searchTracks(String userId, String query, int limit);

    /** Exact lookup by ISRC; empty when not found or the provider can't search by ISRC. */
    Optional<NormalizedTrack> findByIsrc(String userId, String isrc);

    /** Creates a private playlist and returns its provider id. */
    String createPlaylist(String userId, String name, String description);

    void addTracks(String userId, String playlistId, List<String> providerTrackIds);
}
