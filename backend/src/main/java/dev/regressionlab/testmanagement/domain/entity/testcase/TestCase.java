package dev.regressionlab.testmanagement.domain.entity.testcase;

import dev.regressionlab.testmanagement.domain.DomainException;
import java.time.Instant;
import java.util.UUID;

public record TestCase(
        UUID id, TestCaseContent content, TestCaseStatus status, Instant createdAt, Instant updatedAt, long revision
) {
    public static TestCase create(TestCaseContent content, Instant now) {
        return new TestCase(UUID.randomUUID(), content, TestCaseStatus.ACTIVE, now, now, 1);
    }

    public TestCase edit(TestCaseContent newContent, long expectedRevision, Instant now) {
        if (status == TestCaseStatus.ARCHIVED) {
            throw new DomainException(DomainException.Code.TEST_CASE_ARCHIVED, "The test case is archived.");
        }
        requireRevision(expectedRevision);
        if (content.equals(newContent)) {
            return this;
        }
        return new TestCase(id, newContent, status, createdAt, now, revision + 1);
    }

    public TestCase archive(long expectedRevision, Instant now) {
        requireRevision(expectedRevision);
        if (status == TestCaseStatus.ARCHIVED) {
            return this;
        }
        return new TestCase(id, content, TestCaseStatus.ARCHIVED, createdAt, now, revision + 1);
    }

    private void requireRevision(long expectedRevision) {
        if (revision != expectedRevision) {
            throw DomainException.revisionConflict();
        }
    }
}
