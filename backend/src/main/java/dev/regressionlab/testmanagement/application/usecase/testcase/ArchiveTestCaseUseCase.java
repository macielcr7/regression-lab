package dev.regressionlab.testmanagement.application.usecase.testcase;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.repository.testcase.TestCaseRepository;
import java.time.Clock;
import java.util.UUID;

public final class ArchiveTestCaseUseCase {
    private final TestCaseRepository repository;
    private final TransactionRunner transactions;
    private final Clock clock;

    public ArchiveTestCaseUseCase(TestCaseRepository repository, TransactionRunner transactions, Clock clock) {
        this.repository = repository;
        this.transactions = transactions;
        this.clock = clock;
    }

    public TestCase execute(UUID id, long expectedRevision) {
        return transactions.execute(() -> {
            TestCase existing = repository.findByIdForUpdate(id).orElseThrow(ApplicationException::caseNotFound);
            TestCase archived = existing.archive(expectedRevision, clock.instant());
            if (archived != existing) {
                repository.save(archived);
            }
            return archived;
        });
    }
}
