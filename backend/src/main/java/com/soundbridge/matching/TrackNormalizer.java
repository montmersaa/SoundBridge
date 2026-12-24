package com.soundbridge.matching;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/** Reduces titles and artist names to a comparable form: no featuring credits, edition tags, accents or punctuation. */
final class TrackNormalizer {

    // "(feat. X)", "[ft. X]", "(with X)"
    private static final Pattern FEATURING = Pattern.compile("[(\\[]\\s*(feat\\.?|ft\\.?|featuring|with)\\s[^)\\]]*[)\\]]");
    // trailing "feat. X" without brackets
    private static final Pattern FEATURING_TAIL = Pattern.compile("\\s(feat\\.?|ft\\.?|featuring)\\s.*$");
    // "(Remastered 2011)", "[Radio Edit]", "(Official Video)" and similar edition/marketing tags
    private static final Pattern EDITION_BRACKET = Pattern.compile(
            "[(\\[][^)\\]]*(remaster|remastered|version|edit|mix|mono|stereo|deluxe|official|video|audio|lyrics?|explicit|clean)[^)\\]]*[)\\]]");
    // " - Remastered 2011", " - Radio Edit", " - Single Version"
    private static final Pattern EDITION_DASH = Pattern.compile(
            "\\s-\\s.*(remaster|remastered|version|edit|mix|mono|stereo).*$");
    private static final Pattern YOUTUBE_TOPIC = Pattern.compile("\\s-\\stopic$");
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALNUM = Pattern.compile("[^\\p{L}\\p{N}]+");

    private TrackNormalizer() {
    }

    static String title(String raw) {
        if (raw == null) {
            return "";
        }
        String s = raw.toLowerCase(Locale.ROOT);
        s = FEATURING.matcher(s).replaceAll(" ");
        s = EDITION_BRACKET.matcher(s).replaceAll(" ");
        s = EDITION_DASH.matcher(s).replaceAll("");
        s = FEATURING_TAIL.matcher(s).replaceAll("");
        return clean(s);
    }

    static String artist(String raw) {
        if (raw == null) {
            return "";
        }
        String s = YOUTUBE_TOPIC.matcher(raw.toLowerCase(Locale.ROOT).trim()).replaceAll("");
        return clean(s);
    }

    private static String clean(String s) {
        s = DIACRITICS.matcher(Normalizer.normalize(s, Normalizer.Form.NFD)).replaceAll("");
        return NON_ALNUM.matcher(s).replaceAll(" ").trim().replaceAll("\\s+", " ");
    }
}
