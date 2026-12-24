package com.soundbridge.matching;

import java.util.List;

/**
 * Outcome of matching one source track against a target provider.
 *
 * @param match      the chosen target track; null unless {@code status == MATCHED}
 * @param score      similarity of {@code match} (1.0 for ISRC), or of the best candidate when not matched
 * @param candidates best-first candidates for the user to pick from when {@code status == NEEDS_REVIEW}
 */
public record MatchResult(
        NormalizedTrack source,
        Status status,
        Method method,
        NormalizedTrack match,
        double score,
        List<Candidate> candidates) {

    public enum Status { MATCHED, NEEDS_REVIEW, UNMATCHED }

    public enum Method { ISRC, FUZZY, NONE }

    public record Candidate(NormalizedTrack track, double score) {
    }

    static MatchResult isrc(NormalizedTrack source, NormalizedTrack match) {
        return new MatchResult(source, Status.MATCHED, Method.ISRC, match, 1.0, List.of());
    }

    static MatchResult fuzzy(NormalizedTrack source, Candidate best) {
        return new MatchResult(source, Status.MATCHED, Method.FUZZY, best.track(), best.score(), List.of());
    }

    static MatchResult review(NormalizedTrack source, List<Candidate> candidates) {
        return new MatchResult(source, Status.NEEDS_REVIEW, Method.FUZZY, null, candidates.get(0).score(), candidates);
    }

    static MatchResult unmatched(NormalizedTrack source) {
        return new MatchResult(source, Status.UNMATCHED, Method.NONE, null, 0.0, List.of());
    }
}
