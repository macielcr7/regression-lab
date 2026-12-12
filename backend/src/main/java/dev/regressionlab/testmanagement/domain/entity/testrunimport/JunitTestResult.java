package dev.regressionlab.testmanagement.domain.entity.testrunimport;

import dev.regressionlab.testmanagement.domain.entity.testcase.AutomationReference;

public record JunitTestResult(int position, String className, String testName, Status status, String failureNote) {
    public enum Status {
        PASSED, FAILED, SKIPPED
    }

    public AutomationReference reference() {
        return className == null || testName == null ? null : new AutomationReference(className, testName);
    }
}
