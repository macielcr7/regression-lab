package dev.regressionlab.testmanagement.domain.entity.testcase;

import dev.regressionlab.testmanagement.domain.DomainException;
import java.util.regex.Pattern;

/** A normalized link between a catalogue case and its automation test identity. */
public record AutomationReference(String className, String testName) {
    private static final Pattern OUTER_WHITESPACE = Pattern.compile("(?U)\\A\\s+|\\s+\\z");

    public AutomationReference {
        className = normalize(className, "automationRef.className");
        testName = normalize(testName, "automationRef.testName");
    }

    private static String normalize(String value, String field) {
        if (value == null) {
            throw DomainException.invalid(field, "This field is required.");
        }
        if (value.codePointCount(0, value.length()) > 256) {
            throw DomainException.invalid(field, "Use at most 256 characters.");
        }
        if (value.codePoints().anyMatch(AutomationReference::isInvalidCodePoint)) {
            throw DomainException.invalid(field, "This field contains an invalid character.");
        }
        String normalized = OUTER_WHITESPACE.matcher(value).replaceAll("");
        if (normalized.isEmpty()) {
            throw DomainException.invalid(field, "This field is required.");
        }
        return normalized;
    }

    private static boolean isInvalidCodePoint(int point) {
        return point <= 0x1F || point >= 0x7F && point <= 0x9F
                || point >= Character.MIN_SURROGATE && point <= Character.MAX_SURROGATE;
    }
}
