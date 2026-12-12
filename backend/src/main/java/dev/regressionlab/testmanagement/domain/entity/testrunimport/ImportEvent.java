package dev.regressionlab.testmanagement.domain.entity.testrunimport;

import java.time.Instant;
import java.util.UUID;

public record ImportEvent(UUID id, UUID importId, int processingAttempt, Type type, Instant availableAt,
                          String failureCode) {
    public enum Type {
        PROCESS, FAILED
    }

    public static ImportEvent process(UUID importId, int attempt, Instant availableAt) {
        return new ImportEvent(UUID.randomUUID(), importId, attempt, Type.PROCESS, availableAt, null);
    }

    public static ImportEvent failed(UUID importId, int attempt, Instant now, ImportError.Code code) {
        return new ImportEvent(UUID.randomUUID(), importId, attempt, Type.FAILED, now, code.name());
    }
}
