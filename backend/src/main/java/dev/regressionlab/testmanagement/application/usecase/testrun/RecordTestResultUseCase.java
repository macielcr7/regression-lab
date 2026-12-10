package dev.regressionlab.testmanagement.application.usecase.testrun;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import dev.regressionlab.testmanagement.domain.Text;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunRepository;
import java.time.Clock;

public final class RecordTestResultUseCase {
    private final TestRunRepository repository;
    private final TransactionRunner transactions;
    private final Clock clock;

    public RecordTestResultUseCase(TestRunRepository repository, TransactionRunner transactions, Clock clock) {
        this.repository = repository;
        this.transactions = transactions;
        this.clock = clock;
    }

    public TestRun execute(RecordTestResultCommand command) {
        String note = Text.optional(command.note(), "note", 1000);
        return transactions.execute(() -> {
            TestRun run = repository.findByIdForUpdate(command.runId()).orElseThrow(ApplicationException::runNotFound);
            TestRun updated = run.recordResult(command.itemId(), command.status(), note, clock.instant());
            if (updated != run) {
                repository.save(updated);
            }
            return updated;
        });
    }
}
