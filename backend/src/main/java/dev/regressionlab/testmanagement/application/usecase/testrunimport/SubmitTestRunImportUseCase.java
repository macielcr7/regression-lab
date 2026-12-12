package dev.regressionlab.testmanagement.application.usecase.testrunimport;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.IdempotentWrite;
import dev.regressionlab.testmanagement.application.RequestFingerprint;
import dev.regressionlab.testmanagement.application.port.IdempotencyStore;
import dev.regressionlab.testmanagement.application.port.ImportOutbox;
import dev.regressionlab.testmanagement.application.query.TestRunImportQueries;
import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunItem;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportEvent;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImport;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunRepository;
import dev.regressionlab.testmanagement.domain.repository.testrunimport.TestRunImportRepository;
import java.time.Clock;
import java.util.UUID;
import java.util.stream.Collectors;

public final class SubmitTestRunImportUseCase {
    private final TestRunRepository runs;
    private final TestRunImportRepository imports;
    private final TestRunImportQueries queries;
    private final ImportOutbox outbox;
    private final IdempotentWrite writes;
    private final Clock clock;

    public SubmitTestRunImportUseCase(TestRunRepository runs, TestRunImportRepository imports,
                                      TestRunImportQueries queries, ImportOutbox outbox, IdempotentWrite writes,
                                      Clock clock) {
        this.runs = runs;
        this.imports = imports;
        this.queries = queries;
        this.outbox = outbox;
        this.writes = writes;
        this.clock = clock;
    }

    public IdempotentWrite.Result<TestRunImport> execute(SubmitTestRunImportCommand command, IdempotencyStore.Key key) {
        String fingerprint = RequestFingerprint.ofUpload(command.xml(), command.buildUrl());
        return writes.execute(key, fingerprint, () -> {
            var run = runs.findByIdForUpdate(command.runId()).orElseThrow(ApplicationException::runNotFound);
            if (run.status() == TestRunStatus.CLOSED) {
                throw new DomainException(DomainException.Code.TEST_RUN_CLOSED, "The test run is closed.");
            }
            var job = TestRunImport.queued(UUID.randomUUID(), run.id(), command.fileName(), command.buildUrl(),
                    clock.instant());
            var event = ImportEvent.process(job.id(), 1, job.submittedAt());
            var revisions = run.items().stream().collect(Collectors.toUnmodifiableMap(TestRunItem::id,
                    TestRunItem::attemptCount));
            imports.insert(job, event.id(), fingerprint, new TestRunImportRepository.Input(command.xml(), revisions));
            outbox.append(event);
            return job;
        }, TestRunImport::id, id -> queries.find(command.runId(), id).orElseThrow(ApplicationException::importNotFound));
    }
}
