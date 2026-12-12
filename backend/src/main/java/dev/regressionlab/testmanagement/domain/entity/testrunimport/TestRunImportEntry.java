package dev.regressionlab.testmanagement.domain.entity.testrunimport;

import java.util.UUID;

public record TestRunImportEntry(int position, String className, String testName, JunitTestResult.Status sourceStatus,
                                 Disposition disposition, UUID itemId, UUID attemptId) {
    public enum Disposition {
        APPLIED, SKIPPED, INVALID_IDENTITY, AMBIGUOUS, UNMATCHED, CONFLICT
    }

    static TestRunImportEntry from(JunitTestResult test, Disposition disposition, UUID itemId, UUID attemptId) {
        return new TestRunImportEntry(test.position(), test.className(), test.testName(), test.status(), disposition,
                itemId, attemptId);
    }
}
