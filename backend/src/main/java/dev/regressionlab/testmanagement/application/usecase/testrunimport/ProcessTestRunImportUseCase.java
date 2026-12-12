package dev.regressionlab.testmanagement.application.usecase.testrunimport;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.port.ImportOutbox;
import dev.regressionlab.testmanagement.application.port.JunitReportReader;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportError;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportEvent;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportReconciliation;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportTotals;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.JunitTestResult;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImport;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunAttemptRepository;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunRepository;
import dev.regressionlab.testmanagement.domain.repository.testrunimport.TestRunImportRepository;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public final class ProcessTestRunImportUseCase {
    private final TestRunImportRepository imports;
    private final TestRunRepository runs;
    private final TestRunAttemptRepository attempts;
    private final JunitReportReader reader;
    private final ImportOutbox outbox;
    private final TransactionRunner transactions;
    private final Clock clock;

    public ProcessTestRunImportUseCase(TestRunImportRepository imports, TestRunRepository runs,
                                       TestRunAttemptRepository attempts, JunitReportReader reader,
                                       ImportOutbox outbox, TransactionRunner transactions, Clock clock) {
        this.imports = imports;
        this.runs = runs;
        this.attempts = attempts;
        this.reader = reader;
        this.outbox = outbox;
        this.transactions = transactions;
        this.clock = clock;
    }

    public void execute(ImportEvent event) {
        if (event.type() != ImportEvent.Type.PROCESS) {
            throw new IllegalArgumentException("Expected an import processing event.");
        }
        var input = transactions.execute(() -> begin(event));
        if (input.isEmpty()) {
            return;
        }
        try {
            apply(event, input.orElseThrow());
        } catch (JunitReportReader.InvalidReport invalid) {
            decide(event, job -> imports.save(job.rejected(clock.instant(), invalid.code()), event.id()));
        } catch (RuntimeException failure) {
            try {
                decide(event, job -> retryOrFail(job, event));
            } catch (RuntimeException decisionFailure) {
                decisionFailure.addSuppressed(failure);
                throw decisionFailure;
            }
        }
    }

    private Optional<TestRunImportRepository.Input> begin(ImportEvent event) {
        return imports.lockForEvent(event.importId(), event.id())
                .filter(job -> job.accepts(event.processingAttempt()))
                .map(job -> {
                    var now = clock.instant();
                    if (job.nextRetryAt() != null && now.isBefore(job.nextRetryAt())) {
                        throw new IllegalStateException("Import processing is still scheduled.");
                    }
                    var started = job.start(event.processingAttempt(), now);
                    if (started != job) {
                        imports.save(started, event.id());
                    }
                    return imports.readInput(job.id());
                });
    }

    private void apply(ImportEvent event, TestRunImportRepository.Input input) {
        List<JunitTestResult> report = reader.read(input.xml());
        decide(event, job -> {
            var run = runs.findByIdForUpdate(job.runId()).orElseThrow(ApplicationException::runNotFound);
            var now = clock.instant();
            if (run.status() == TestRunStatus.CLOSED) {
                imports.save(job.rejected(now, ImportError.Code.TEST_RUN_CLOSED), event.id());
                return;
            }

            var result = ImportReconciliation.apply(run, job.id(), input.revisions(), report, now);
            if (!result.attempts().isEmpty()) {
                result.attempts().forEach(attempts::save);
                runs.save(result.run());
            }
            imports.saveEntries(job.id(), result.entries());
            imports.save(job.completed(now, ImportTotals.from(result.entries())), event.id());
        });
    }

    private void decide(ImportEvent event, Consumer<TestRunImport> operation) {
        transactions.execute(() -> {
            imports.lockForEvent(event.importId(), event.id())
                    .filter(job -> job.status() == TestRunImport.Status.PROCESSING
                            && job.processingAttempts() == event.processingAttempt())
                    .ifPresent(operation);
            return null;
        });
    }

    private void retryOrFail(TestRunImport job, ImportEvent current) {
        var now = clock.instant();
        var decided = job.afterProcessingFailure(now);
        if (decided.status() == TestRunImport.Status.RETRY_SCHEDULED) {
            var next = ImportEvent.process(job.id(), current.processingAttempt() + 1, decided.nextRetryAt());
            imports.save(decided, next.id());
            outbox.append(next);
        } else {
            imports.save(decided, current.id());
            outbox.append(ImportEvent.failed(job.id(), current.processingAttempt(), now, decided.error().code()));
        }
    }
}
