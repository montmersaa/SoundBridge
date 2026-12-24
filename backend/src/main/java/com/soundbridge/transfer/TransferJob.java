package com.soundbridge.transfer;

import com.soundbridge.common.dto.Provider;
import com.soundbridge.matching.MatchResult;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * One playlist transfer. The counts record the automatic matching outcome; later manual
 * resolutions change the track rows, not these counts.
 */
@Entity
@Table(name = "transfer_job")
@Getter @Setter @NoArgsConstructor
public class TransferJob {

    public enum Status { PENDING, RUNNING, COMPLETED, FAILED }

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_provider", nullable = false)
    private Provider sourceProvider;

    @Column(name = "source_playlist_id", nullable = false)
    private String sourcePlaylistId;

    @Column(name = "source_playlist_name")
    private String sourcePlaylistName;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_provider", nullable = false)
    private Provider targetProvider;

    @Column(name = "target_playlist_id")
    private String targetPlaylistId;

    @Column(name = "target_playlist_name", nullable = false)
    private String targetPlaylistName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PENDING;

    @Column(name = "total_tracks", nullable = false)
    private int totalTracks;

    @Column(name = "processed_tracks", nullable = false)
    private int processedTracks;

    @Column(name = "matched_count", nullable = false)
    private int matchedCount;

    @Column(name = "review_count", nullable = false)
    private int reviewCount;

    @Column(name = "unmatched_count", nullable = false)
    private int unmatchedCount;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    void start(int total) {
        status = Status.RUNNING;
        startedAt = Instant.now();
        totalTracks = total;
    }

    void record(MatchResult.Status outcome) {
        processedTracks++;
        switch (outcome) {
            case MATCHED -> matchedCount++;
            case NEEDS_REVIEW -> reviewCount++;
            case UNMATCHED -> unmatchedCount++;
        }
    }

    void complete() {
        status = Status.COMPLETED;
        finishedAt = Instant.now();
    }

    void fail(String message) {
        status = Status.FAILED;
        errorMessage = message;
        finishedAt = Instant.now();
    }
}
