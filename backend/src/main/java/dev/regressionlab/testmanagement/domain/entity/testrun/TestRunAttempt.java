package dev.regressionlab.testmanagement.domain.entity.testrun;

import dev.regressionlab.testmanagement.domain.DomainException;
import java.time.Instant;
import java.util.UUID;

public record TestRunAttempt(
        UUID id, UUID itemId, int number, ExecutionStatus status, String note,
        String defectUrl, Instant recordedAt, Origin origin, UUID importId
) {
    public enum Origin {
        MIGRATED, RECORDED, IMPORTED
    }

    public TestRunAttempt(UUID id, UUID itemId, int number, ExecutionStatus status, String note,
                          String defectUrl, Instant recordedAt, Origin origin) {
        this(id, itemId, number, status, note, defectUrl, recordedAt, origin, null);
    }

    public TestRunAttempt {
        if ((origin == Origin.IMPORTED) != (importId != null)) {
            throw new IllegalArgumentException("Only imported attempts have an import ID.");
        }
    }

    static TestRunAttempt record(UUID itemId, int number, ExecutionStatus status, String note,
                                 String defectUrl, Instant now) {
        validateResult(status, note);
        return new TestRunAttempt(UUID.randomUUID(), itemId, number, status, note, defectUrl, now,
                Origin.RECORDED, null);
    }

    static TestRunAttempt imported(UUID itemId, int number, ExecutionStatus status, String note,
                                   UUID importId, Instant now) {
        if (importId == null) {
            throw DomainException.invalid("importId", "An import ID is required.");
        }
        validateResult(status, note);
        return new TestRunAttempt(UUID.randomUUID(), itemId, number, status, note, null, now,
                Origin.IMPORTED, importId);
    }

    private static void validateResult(ExecutionStatus status, String note) {
        if (status == null || status == ExecutionStatus.PENDING) {
            throw DomainException.invalid("status", "Choose PASSED, FAILED or BLOCKED.");
        }
        if (status != ExecutionStatus.PASSED && note == null) {
            throw new DomainException(DomainException.Code.RESULT_NOTE_REQUIRED, "note",
                    "A note is required for failed or blocked results.");
        }
    }
}
