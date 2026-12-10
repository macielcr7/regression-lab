package dev.regressionlab.testmanagement.application.usecase.testcase;

import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import dev.regressionlab.testmanagement.domain.repository.testcase.TestCaseRepository;
import java.time.Clock;

public final class CreateTestCaseUseCase {
    private final TestCaseRepository repository;
    private final TransactionRunner transactions;
    private final Clock clock;

    public CreateTestCaseUseCase(TestCaseRepository repository, TransactionRunner transactions, Clock clock) {
        this.repository = repository;
        this.transactions = transactions;
        this.clock = clock;
    }

    public TestCase execute(TestCaseContent content) {
        return transactions.execute(() -> {
            TestCase testCase = TestCase.create(content, clock.instant());
            repository.save(testCase);
            return testCase;
        });
    }
}
