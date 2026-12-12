package dev.regressionlab.testmanagement.domain;

import java.net.URI;
import java.util.regex.Pattern;

public final class Text {
    private static final Pattern OUTER_WHITESPACE = Pattern.compile("(?U)\\A\\s+|\\s+\\z");
    private static final Pattern WHITESPACE = Pattern.compile("(?U)\\s");

    private Text() {
    }

    public static String required(String value, String field, int limit) {
        String normalized = optional(value, field, limit);
        if (normalized == null) {
            throw DomainException.invalid(field, "This field is required.");
        }
        return normalized;
    }

    public static String optional(String value, String field, int limit) {
        if (value == null) {
            return null;
        }
        if (value.codePointCount(0, value.length()) > limit) {
            throw DomainException.invalid(field, "Use at most " + limit + " characters.");
        }
        if (value.codePoints().anyMatch(Text::invalidCodePoint)) {
            throw DomainException.invalid(field, "This field contains an invalid character.");
        }
        String normalized = OUTER_WHITESPACE.matcher(value).replaceAll("");
        return normalized.isEmpty() ? null : normalized;
    }

    public static String defectUrl(String value) {
        return httpUrl(value, "defectUrl");
    }

    public static String httpUrl(String value, String field) {
        if (value == null) {
            return null;
        }
        if (value.codePointCount(0, value.length()) > 500 || WHITESPACE.matcher(value).find()
                || value.codePoints().anyMatch(Text::invalidCodePoint)) {
            throw invalidUrl(field);
        }
        URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException error) {
            throw invalidUrl(field);
        }
        if (uri.getHost() == null || uri.getRawUserInfo() != null || uri.getPort() > 65535
                || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
            throw invalidUrl(field);
        }
        return value;
    }

    private static DomainException invalidUrl(String field) {
        return DomainException.invalid(field, "Use an absolute HTTP or HTTPS URL of up to 500 characters.");
    }

    private static boolean invalidCodePoint(int point) {
        boolean control = point <= 0x1F || point >= 0x7F && point <= 0x9F;
        boolean allowedFormatting = point == '\t' || point == '\n' || point == '\r';
        return control && !allowedFormatting || point >= Character.MIN_SURROGATE && point <= Character.MAX_SURROGATE;
    }
}
