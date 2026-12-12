package dev.regressionlab.testmanagement.domain.entity.testrunimport;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TestRunImport(UUID id, UUID runId, String fileName, String buildUrl, Status status,
                            int processingAttempts, Instant submittedAt, Instant updatedAt,
                            Instant nextRetryAt, Instant finishedAt, ImportTotals totals, ImportError error) {
    private static final List<Duration> RETRY_DELAYS = List.of(
            Duration.ofSeconds(10), Duration.ofSeconds(30), Duration.ofMinutes(2));

    public enum Status {
        QUEUED, PROCESSING, RETRY_SCHEDULED, COMPLETED, REJECTED, FAILED
    }

    public static TestRunImport queued(UUID id, UUID runId, String fileName, String buildUrl, Instant now) {
        return new TestRunImport(id, runId, fileName, buildUrl, Status.QUEUED, 0, now, now, null, null, null, null);
    }

    public boolean accepts(int attempt) {
        return switch (status) {
            case QUEUED, RETRY_SCHEDULED -> attempt == processingAttempts + 1;
            case PROCESSING -> attempt == processingAttempts;
            case COMPLETED, REJECTED, FAILED -> false;
        };
    }

    public TestRunImport start(int attempt, Instant now) {
        if (status == Status.PROCESSING) {
            return this;
        }
        return new TestRunImport(id, runId, fileName, buildUrl, Status.PROCESSING, attempt, submittedAt, now,
                null, null, null, null);
    }

    public TestRunImport completed(Instant now, ImportTotals report) {
        return terminal(Status.COMPLETED, now, report, null);
    }

    public TestRunImport rejected(Instant now, ImportError.Code code) {
        return terminal(Status.REJECTED, now, null, code.problem());
    }

    public TestRunImport afterProcessingFailure(Instant now) {
        if (processingAttempts > RETRY_DELAYS.size()) {
            return terminal(Status.FAILED, now, null, ImportError.Code.IMPORT_PROCESSING_FAILED.problem());
        }
        Instant next = now.plus(RETRY_DELAYS.get(processingAttempts - 1));
        return new TestRunImport(id, runId, fileName, buildUrl, Status.RETRY_SCHEDULED, processingAttempts,
                submittedAt, now, next, null, null, null);
    }

    private TestRunImport terminal(Status end, Instant now, ImportTotals report, ImportError problem) {
        return new TestRunImport(id, runId, fileName, buildUrl, end, processingAttempts, submittedAt, now, null,
                now, report, problem);
    }
}
