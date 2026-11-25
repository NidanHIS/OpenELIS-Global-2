package org.openelisglobal.common.util;

import java.util.Locale;

/**
 * Turns free text typed by a user into a safe SQL {@code LIKE} / {@code ILIKE}
 * "contains" pattern.
 *
 * <p>
 * Without escaping, {@code %} and {@code _} typed by a user act as wildcards
 * (searching {@code %} matches every row). PostgreSQL uses backslash as the
 * default {@code LIKE} escape character, so escaping {@code \ % _} with a
 * backslash makes them match literally, with no {@code ESCAPE} clause needed.
 */
public final class LikeSearchUtil {

    private LikeSearchUtil() {
    }

    /**
     * Trims, collapses internal whitespace to single spaces and lower-cases.
     *
     * @return the normalized term, or {@code null} when the input is null or blank
     */
    public static String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String collapsed = raw.trim().replaceAll("\\s+", " ");
        return collapsed.isEmpty() ? null : collapsed.toLowerCase(Locale.ROOT);
    }

    /** Escapes the LIKE metacharacters {@code \ % _} with a backslash. */
    public static String escape(String term) {
        if (term == null) {
            return null;
        }
        return term.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * Normalized, escaped "contains" pattern: {@code %term%}.
     *
     * @return the pattern, or {@code null} when the input is null or blank
     */
    public static String containsPattern(String raw) {
        String normalized = normalize(raw);
        return normalized == null ? null : "%" + escape(normalized) + "%";
    }
}
