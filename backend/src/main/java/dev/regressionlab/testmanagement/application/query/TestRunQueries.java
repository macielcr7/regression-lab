package dev.regressionlab.testmanagement.application.query;

import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TestRunQueries {
    PageResult<TestRunOverview> list(TestRunStatus status, String search, PageRequest page);

    List<TestRun> findForComparison(UUID baselineId, UUID currentId);

    Optional<TestRun> findById(UUID id);

    boolean exists(UUID id);
}
