package dev.regressionlab.testmanagement.domain.entity.testcase;

import dev.regressionlab.testmanagement.domain.DomainException;
import java.time.Instant;
import java.util.UUID;

public record TestCase(
        UUID id, TestCaseContent content, TestCaseStatus status, Instant createdAt, Instant updatedAt
) {
    public static TestCase create(TestCaseContent content, Instant now) {
        return new TestCase(UUID.randomUUID(), content, TestCaseStatus.ACTIVE, now, now);
    }

    public TestCase edit(TestCaseContent newContent, Instant now) {
        if (status == TestCaseStatus.ARCHIVED) {
            throw new DomainException(DomainException.Code.TEST_CASE_ARCHIVED, "The test case is archived.");
        }
        return new TestCase(id, newContent, status, createdAt, now);
    }

    public TestCase archive(Instant now) {
        if (status == TestCaseStatus.ARCHIVED) {
            return this;
        }
        return new TestCase(id, content, TestCaseStatus.ARCHIVED, createdAt, now);
    }
}
