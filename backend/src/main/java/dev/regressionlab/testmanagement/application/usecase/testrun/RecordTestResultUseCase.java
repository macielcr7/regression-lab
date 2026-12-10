package dev.regressionlab.testmanagement.application.usecase.testrun;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.IdempotentWrite;
import dev.regressionlab.testmanagement.application.RequestFingerprint;
import dev.regressionlab.testmanagement.application.port.IdempotencyStore;
import dev.regressionlab.testmanagement.application.query.TestRunQueries;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunRepository;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunAttemptRepository;
import java.time.Clock;

public final class RecordTestResultUseCase {
    private final TestRunRepository repository;
    private final TestRunAttemptRepository attempts;
    private final TestRunQueries queries;
    private final IdempotentWrite writes;
    private final Clock clock;

    public RecordTestResultUseCase(TestRunRepository repository, TestRunAttemptRepository attempts,
                                   TestRunQueries queries, IdempotentWrite writes, Clock clock) {
        this.repository = repository;
        this.attempts = attempts;
        this.queries = queries;
        this.writes = writes;
        this.clock = clock;
    }

    public IdempotentWrite.Result<TestRun> execute(RecordTestResultCommand command, IdempotencyStore.Key key) {
        String fingerprint = RequestFingerprint.of(command.originalTag(), command.status().name(),
                command.note(), command.defectUrl());
        return writes.execute(key, fingerprint, () -> {
            TestRun run = repository.findByIdForUpdate(command.runId()).orElseThrow(ApplicationException::runNotFound);
            var recorded = run.recordResult(command.itemId(), command.expectedRevision(), command.status(),
                    command.note(), command.defectUrl(), clock.instant());
            attempts.save(recorded.attempt());
            repository.save(recorded.run());
            return recorded.run();
        }, TestRun::id, id -> queries.findById(id).orElseThrow(ApplicationException::runNotFound));
    }
}
