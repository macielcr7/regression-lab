package dev.regressionlab.testmanagement.infra.api.controller.testrunimport;

import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportError;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportTotals;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImport;
import java.time.Instant;
import java.util.UUID;

record TestRunImportResponse(UUID id, UUID runId, String fileName, String buildUrl, TestRunImport.Status status,
                             int processingAttempts, Instant submittedAt, Instant updatedAt,
                             Instant nextRetryAt, Instant finishedAt, ImportTotals totals, ImportError error) {
    static TestRunImportResponse from(TestRunImport job) {
        return new TestRunImportResponse(job.id(), job.runId(), job.fileName(), job.buildUrl(), job.status(),
                job.processingAttempts(), job.submittedAt(), job.updatedAt(), job.nextRetryAt(),
                job.finishedAt(), job.totals(), job.error());
    }
}
