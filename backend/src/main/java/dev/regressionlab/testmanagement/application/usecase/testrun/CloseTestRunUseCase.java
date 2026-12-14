package dev.regressionlab.testmanagement.application.usecase.testrun;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.port.QualityGateStore;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import dev.regressionlab.testmanagement.application.usecase.qualitygate.GetQualityGateUseCase;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunRepository;
import java.time.Clock;
import java.util.UUID;

public final class CloseTestRunUseCase {
    private final TestRunRepository repository;
    private final TransactionRunner transactions;
    private final QualityGateStore store;
    private final GetQualityGateUseCase gates;
    private final Clock clock;

    public CloseTestRunUseCase(TestRunRepository repository, TransactionRunner transactions, Clock clock,
                               QualityGateStore store, GetQualityGateUseCase gates) {
        this.store = store;
        this.gates = gates;
        this.repository = repository;
        this.transactions = transactions;
        this.clock = clock;
    }

    public TestRun execute(UUID id) {
        return transactions.execute(() -> {
            TestRun run = repository.findByIdForUpdate(id).orElseThrow(ApplicationException::runNotFound);
            TestRun closed = run.close(clock.instant());
            if (closed != run) {
                var report = gates.evaluate(closed);
                store.save(report);
                closed = closed.decided(report.decision());
                repository.save(closed);
            }
            return closed;
        });
    }
}
