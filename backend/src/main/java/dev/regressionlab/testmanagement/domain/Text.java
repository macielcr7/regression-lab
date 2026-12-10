package dev.regressionlab.testmanagement.domain;

public final class Text {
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
        String normalized = value.strip();
        return normalized.isEmpty() ? null : normalized;
    }
}
