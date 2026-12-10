package dev.regressionlab.testmanagement.domain.entity.testrun;

import dev.regressionlab.testmanagement.domain.DomainException;
import java.time.Instant;
import java.util.UUID;

public record TestRunAttempt(
        UUID id, UUID itemId, int number, ExecutionStatus status, String note,
        String defectUrl, Instant recordedAt, Origin origin
) {
    public enum Origin {
        MIGRATED, RECORDED
    }

    static TestRunAttempt record(UUID itemId, int number, ExecutionStatus status, String note,
                                 String defectUrl, Instant now) {
        if (status == null || status == ExecutionStatus.PENDING) {
            throw DomainException.invalid("status", "Choose PASSED, FAILED or BLOCKED.");
        }
        if (status != ExecutionStatus.PASSED && note == null) {
            throw new DomainException(DomainException.Code.RESULT_NOTE_REQUIRED, "note",
                    "A note is required for failed or blocked results.");
        }
        return new TestRunAttempt(UUID.randomUUID(), itemId, number, status, note, defectUrl, now, Origin.RECORDED);
    }
}
