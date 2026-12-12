package dev.regressionlab.testmanagement.application.usecase.testcase;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import dev.regressionlab.testmanagement.domain.repository.testcase.TestCaseRepository;
import java.time.Clock;
import java.util.UUID;

public final class UpdateTestCaseUseCase {
    private final TestCaseRepository repository;
    private final TransactionRunner transactions;
    private final Clock clock;

    public UpdateTestCaseUseCase(TestCaseRepository repository, TransactionRunner transactions, Clock clock) {
        this.repository = repository;
        this.transactions = transactions;
        this.clock = clock;
    }

    public TestCase execute(UUID id, TestCaseContent content, long expectedRevision) {
        return execute(id, content, true, expectedRevision);
    }

    public TestCase execute(UUID id, TestCaseContent content, boolean automationRefProvided, long expectedRevision) {
        return transactions.execute(() -> {
            TestCase existing = repository.findByIdForUpdate(id).orElseThrow(ApplicationException::caseNotFound);
            TestCaseContent updatedContent = automationRefProvided ? content
                    : content.withAutomationRef(existing.content().automationRef());
            TestCase updated = existing.edit(updatedContent, expectedRevision, clock.instant());
            if (updated != existing) {
                repository.save(updated);
            }
            return updated;
        });
    }
}
