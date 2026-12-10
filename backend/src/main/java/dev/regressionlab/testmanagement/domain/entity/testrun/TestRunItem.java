package dev.regressionlab.testmanagement.domain.entity.testrun;

import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.Text;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record TestRunItem(
        UUID id, UUID caseId, int position, TestCaseContent snapshot,
        ExecutionStatus status, String note, Instant recordedAt
) {
    static TestRunItem pending(TestCase testCase, int position) {
        return new TestRunItem(UUID.randomUUID(), testCase.id(), position, testCase.content(),
                ExecutionStatus.PENDING, null, null);
    }

    TestRunItem record(ExecutionStatus result, String observation, Instant now) {
        if (result == null || result == ExecutionStatus.PENDING) {
            throw DomainException.invalid("status", "Choose PASSED, FAILED or BLOCKED.");
        }
        String normalized = Text.optional(observation, "note", 1000);
        if (result != ExecutionStatus.PASSED && normalized == null) {
            throw new DomainException(DomainException.Code.RESULT_NOTE_REQUIRED, "note",
                    "A note is required for failed or blocked results.");
        }
        if (result == status && Objects.equals(note, normalized)) {
            return this;
        }
        return new TestRunItem(id, caseId, position, snapshot, result, normalized, now);
    }
}
