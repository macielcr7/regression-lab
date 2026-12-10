package dev.regressionlab.testmanagement.infra.api;

import dev.regressionlab.testmanagement.application.query.PageRequest;
import dev.regressionlab.testmanagement.domain.DomainException;
import java.util.UUID;

public final class RequestValues {
    private RequestValues() {
    }

    public static UUID uuid(String value, String field) {
        if (value == null) {
            throw DomainException.invalid(field, "Use a valid UUID.");
        }
        try {
            UUID id = UUID.fromString(value);
            if (id.toString().equalsIgnoreCase(value)) {
                return id;
            }
        } catch (IllegalArgumentException ignored) {
            // The same response covers malformed UUIDs and noncanonical representations.
        }
        throw DomainException.invalid(field, "Use a valid UUID.");
    }

    public static <E extends Enum<E>> E enumeration(String value, Class<E> type, String field) {
        if (value != null) {
            try {
                return Enum.valueOf(type, value);
            } catch (IllegalArgumentException ignored) {
                // Report invalid enum names with the associated request field.
            }
        }
        throw DomainException.invalid(field, "Choose a valid " + field + ".");
    }

    public static PageRequest page(String page, String size) {
        return new PageRequest(number(page, 0, "page"), number(size, 20, "size"));
    }

    private static int number(String value, int fallback, String field) {
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException error) {
            throw DomainException.invalid(field, "Use an integer.");
        }
    }
}
