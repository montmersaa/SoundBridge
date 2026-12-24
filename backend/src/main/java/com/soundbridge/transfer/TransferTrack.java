package com.soundbridge.transfer;

import com.soundbridge.matching.MatchResult;
import com.soundbridge.matching.NormalizedTrack;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.List;
import java.util.UUID;

/** One source track of a transfer and what happened to it. */
@Entity
@Table(name = "transfer_track")
@Getter @Setter @NoArgsConstructor
public class TransferTrack {

    /** The matcher's outcome, plus the two states only a user can reach. */
    public enum Status { MATCHED, NEEDS_REVIEW, UNMATCHED, RESOLVED, SKIPPED }

    @Id
    @GeneratedValue
    private UUID id;

    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(nullable = false)
    private int position;

    @Column(name = "source_track_id")
    private String sourceTrackId;

    @Column(name = "source_title")
    private String sourceTitle;

    @Column(name = "source_artists")
    private String sourceArtists;

    @Column(name = "source_album")
    private String sourceAlbum;

    @Column(name = "source_duration_ms", nullable = false)
    private long sourceDurationMs;

    @Column(name = "source_isrc")
    private String sourceIsrc;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MatchResult.Method method;

    @Column(nullable = false)
    private double score;

    @Column(name = "target_track_id")
    private String targetTrackId;

    @Column(name = "target_title")
    private String targetTitle;

    @Column(name = "target_artists")
    private String targetArtists;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<TrackCandidate> candidates;

    static TransferTrack from(UUID jobId, int position, MatchResult result) {
        TransferTrack t = new TransferTrack();
        NormalizedTrack src = result.source();
        t.jobId = jobId;
        t.position = position;
        t.sourceTrackId = src.providerTrackId();
        t.sourceTitle = src.title();
        t.sourceArtists = joinArtists(src.artists());
        t.sourceAlbum = src.album();
        t.sourceDurationMs = src.durationMs();
        t.sourceIsrc = src.isrc();
        t.status = Status.valueOf(result.status().name());
        t.method = result.method();
        t.score = result.score();
        if (result.match() != null) {
            t.targetTrackId = result.match().providerTrackId();
            t.targetTitle = result.match().title();
            t.targetArtists = joinArtists(result.match().artists());
        }
        t.candidates = result.candidates().stream()
                .map(c -> TrackCandidate.of(c.track(), c.score()))
                .toList();
        return t;
    }

    boolean awaitsUser() {
        return status == Status.NEEDS_REVIEW || status == Status.UNMATCHED;
    }

    void resolve(String trackId) {
        status = Status.RESOLVED;
        targetTrackId = trackId;
        (candidates == null ? List.<TrackCandidate>of() : candidates).stream().filter(c -> c.trackId().equals(trackId)).findFirst().ifPresentOrElse(c -> {
            targetTitle = c.title();
            targetArtists = c.artists();
        }, () -> {
            targetTitle = null;
            targetArtists = null;
        });
    }

    void skip() {
        status = Status.SKIPPED;
    }

    static String joinArtists(List<String> artists) {
        return artists == null ? null : String.join(", ", artists);
    }
}
