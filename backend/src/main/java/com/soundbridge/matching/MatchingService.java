package com.soundbridge.matching;

import com.soundbridge.provider.StreamingProviderAdapter;
import org.apache.commons.text.similarity.JaroWinklerSimilarity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Cascading matcher: ISRC exact match first, then fuzzy title/artist scoring with a duration filter.
 * Anything below the accept threshold, or with a near-tie at the top, goes to manual review.
 */
@Service
public class MatchingService {

    private static final double TITLE_WEIGHT = 0.6;
    private static final double ARTIST_WEIGHT = 0.4;
    private static final int MAX_REVIEW_CANDIDATES = 3;

    private final JaroWinklerSimilarity similarity = new JaroWinklerSimilarity();
    private final double acceptThreshold;
    private final double tieMargin;
    private final long durationToleranceMs;
    private final int searchLimit;

    public MatchingService(
            @Value("${soundbridge.matching.accept-threshold:0.85}") double acceptThreshold,
            @Value("${soundbridge.matching.tie-margin:0.02}") double tieMargin,
            @Value("${soundbridge.matching.duration-tolerance-ms:3000}") long durationToleranceMs,
            @Value("${soundbridge.matching.search-limit:5}") int searchLimit) {
        this.acceptThreshold = acceptThreshold;
        this.tieMargin = tieMargin;
        this.durationToleranceMs = durationToleranceMs;
        this.searchLimit = searchLimit;
    }

    public MatchResult match(String userId, NormalizedTrack source, StreamingProviderAdapter target) {
        if (source.isrc() != null && !source.isrc().isBlank()) {
            Optional<NormalizedTrack> exact = target.findByIsrc(userId, source.isrc());
            if (exact.isPresent()) {
                return MatchResult.isrc(source, exact.get());
            }
        }

        List<MatchResult.Candidate> ranked = target.searchTracks(userId, searchQuery(source), searchLimit).stream()
                .filter(c -> withinDuration(source, c))
                .map(c -> new MatchResult.Candidate(c, score(source, c)))
                .sorted(Comparator.comparingDouble(MatchResult.Candidate::score).reversed())
                .toList();

        if (ranked.isEmpty()) {
            return MatchResult.unmatched(source);
        }
        MatchResult.Candidate best = ranked.get(0);
        boolean nearTie = ranked.size() > 1 && best.score() - ranked.get(1).score() < tieMargin;
        if (best.score() >= acceptThreshold && !nearTie) {
            return MatchResult.fuzzy(source, best);
        }
        return MatchResult.review(source, ranked.subList(0, Math.min(MAX_REVIEW_CANDIDATES, ranked.size())));
    }

    double score(NormalizedTrack source, NormalizedTrack candidate) {
        double title = similarity.apply(TrackNormalizer.title(source.title()), TrackNormalizer.title(candidate.title()));
        return TITLE_WEIGHT * title + ARTIST_WEIGHT * artistScore(source.artists(), candidate.artists());
    }

    /** Best pairwise similarity, so artist order and extra featured artists don't matter. */
    private double artistScore(List<String> source, List<String> candidate) {
        if (source == null || source.isEmpty() || candidate == null || candidate.isEmpty()) {
            return 0.0;
        }
        double best = 0.0;
        for (String a : source) {
            for (String b : candidate) {
                best = Math.max(best, similarity.apply(TrackNormalizer.artist(a), TrackNormalizer.artist(b)));
            }
        }
        return best;
    }

    /** Unknown durations (0) can't be compared, so they pass the filter. */
    private boolean withinDuration(NormalizedTrack source, NormalizedTrack candidate) {
        if (source.durationMs() <= 0 || candidate.durationMs() <= 0) {
            return true;
        }
        return Math.abs(source.durationMs() - candidate.durationMs()) <= durationToleranceMs;
    }

    private static String searchQuery(NormalizedTrack source) {
        String artist = source.artists() == null || source.artists().isEmpty() ? "" : source.artists().get(0);
        return (TrackNormalizer.title(source.title()) + " " + TrackNormalizer.artist(artist)).trim();
    }
}
