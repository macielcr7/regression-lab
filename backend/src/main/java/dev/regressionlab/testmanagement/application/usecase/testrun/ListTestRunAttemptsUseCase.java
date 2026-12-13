package dev.regressionlab.testmanagement.application.usecase.testrun;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.query.PageRequest;
import dev.regressionlab.testmanagement.application.query.PageResult;
import dev.regressionlab.testmanagement.application.query.TestRunAttemptQueries;
import dev.regressionlab.testmanagement.application.query.TestRunAttemptQueries.HistoryEntry;
import dev.regressionlab.testmanagement.application.query.TestRunQueries;
import dev.regressionlab.testmanagement.domain.DomainException;
import java.util.UUID;

public final class ListTestRunAttemptsUseCase {
    private final TestRunQueries runs;
    private final TestRunAttemptQueries attempts;

    public ListTestRunAttemptsUseCase(TestRunQueries runs, TestRunAttemptQueries attempts) {
        this.runs = runs;
        this.attempts = attempts;
    }

    public PageResult<HistoryEntry> execute(UUID runId, UUID itemId, PageRequest page) {
        if (!runs.exists(runId)) {
            throw ApplicationException.runNotFound();
        }
        if (!attempts.itemBelongsToRun(runId, itemId)) {
            throw new DomainException(DomainException.Code.TEST_RUN_ITEM_NOT_FOUND, "The item does not belong to this run.");
        }
        return attempts.list(itemId, page);
    }
}
