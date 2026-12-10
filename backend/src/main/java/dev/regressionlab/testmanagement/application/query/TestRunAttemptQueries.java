package dev.regressionlab.testmanagement.application.query;

import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunAttempt;
import java.util.UUID;

public interface TestRunAttemptQueries {
    boolean itemBelongsToRun(UUID runId, UUID itemId);

    PageResult<TestRunAttempt> list(UUID itemId, PageRequest page);
}
