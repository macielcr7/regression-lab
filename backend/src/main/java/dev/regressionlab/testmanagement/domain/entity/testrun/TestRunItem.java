package dev.regressionlab.testmanagement.domain.entity.testrun;

import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import dev.regressionlab.testmanagement.domain.entity.testcase.AutomationReference;
import java.time.Instant;
import java.util.UUID;

public record TestRunItem(
        UUID id, UUID caseId, int position, TestCaseContent snapshot,
        ExecutionStatus status, String note, Instant recordedAt, int attemptCount
) {
    public AutomationReference automationRef() {
        return snapshot.automationRef();
    }

    static TestRunItem pending(TestCase testCase, int position) {
        return new TestRunItem(UUID.randomUUID(), testCase.id(), position, testCase.content(),
                ExecutionStatus.PENDING, null, null, 0);
    }

    TestRunItem withResult(TestRunAttempt attempt) {
        return new TestRunItem(id, caseId, position, snapshot, attempt.status(), attempt.note(),
                attempt.recordedAt(), attempt.number());
    }
}
