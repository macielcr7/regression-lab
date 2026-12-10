package dev.regressionlab.testmanagement.infra.api;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;

public final class WriteHeaders {
    public static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    public static final String IDEMPOTENCY_REPLAYED = "Idempotency-Replayed";
    private static final Pattern TAG = Pattern.compile("\"[A-Za-z0-9._:-]{1,128}\"");
    private static final Pattern KEY = Pattern.compile(
            "(?i)[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");

    private WriteHeaders() {
    }

    public record Precondition(String tag, long revision) {
    }

    public static String caseTag(UUID caseId, long revision) {
        return tag("case", caseId, revision);
    }

    public static String resultTag(UUID itemId, long revision) {
        return tag("result", itemId, revision);
    }

    public static long caseRevision(HttpHeaders headers, UUID caseId) {
        return precondition(headers, "case", caseId).revision();
    }

    public static Precondition resultRevision(HttpHeaders headers, UUID itemId) {
        return precondition(headers, "result", itemId);
    }

    public static UUID idempotencyKey(HttpHeaders headers) {
        String value = single(headers.get(IDEMPOTENCY_KEY), KEY,
                new ApiInputException(400, "IDEMPOTENCY_KEY_REQUIRED", "Send an Idempotency-Key for this write."),
                new ApiInputException(400, "INVALID_IDEMPOTENCY_KEY", "Send a single UUID v4 as Idempotency-Key."));
        return UUID.fromString(value);
    }

    private static Precondition precondition(HttpHeaders headers, String kind, UUID id) {
        String value = single(headers.get(HttpHeaders.IF_MATCH), TAG,
                new ApiInputException(428, "PRECONDITION_REQUIRED", "Read the current resource and send If-Match."),
                new ApiInputException(400, "INVALID_PRECONDITION", "Send exactly one quoted strong tag as If-Match."));
        String prefix = "\"" + kind + "-" + id + "-";
        long revision = -1;
        if (value.startsWith(prefix)) {
            try {
                long parsed = Long.parseLong(value.substring(prefix.length(), value.length() - 1));
                if (parsed >= 0 && value.equals(tag(kind, id, parsed))) {
                    revision = parsed;
                }
            } catch (NumberFormatException ignored) {
                // A valid tag for a different representation fails the revision check.
            }
        }
        return new Precondition(value, revision);
    }

    private static String tag(String kind, UUID id, long revision) {
        return "\"" + kind + "-" + id + "-" + revision + "\"";
    }

    private static String single(List<String> values, Pattern pattern, ApiInputException missing, ApiInputException malformed) {
        if (values == null || values.isEmpty()) {
            throw missing;
        }
        String value = values.getFirst().strip();
        if (values.size() != 1 || !pattern.matcher(value).matches()) {
            throw malformed;
        }
        return value;
    }
}
