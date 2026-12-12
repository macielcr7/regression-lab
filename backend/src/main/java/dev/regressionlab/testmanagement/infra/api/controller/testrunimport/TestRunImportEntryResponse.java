package dev.regressionlab.testmanagement.infra.api.controller.testrunimport;

import dev.regressionlab.testmanagement.domain.entity.testrunimport.JunitTestResult;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry;
import java.util.UUID;

record TestRunImportEntryResponse(int position, String className, String testName, JunitTestResult.Status sourceStatus,
                                  TestRunImportEntry.Disposition disposition, UUID itemId, UUID attemptId) {
    static TestRunImportEntryResponse from(TestRunImportEntry entry) {
        return new TestRunImportEntryResponse(entry.position(), entry.className(), entry.testName(), entry.sourceStatus(),
                entry.disposition(), entry.itemId(), entry.attemptId());
    }
}
