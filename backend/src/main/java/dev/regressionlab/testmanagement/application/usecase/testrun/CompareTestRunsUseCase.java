package dev.regressionlab.testmanagement.application.usecase.testrun;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.query.TestRunQueries;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunComparison;
import java.util.List;
import java.util.UUID;

public final class CompareTestRunsUseCase {
    private final TestRunQueries queries;

    public CompareTestRunsUseCase(TestRunQueries queries) {
        this.queries = queries;
    }

    public TestRunComparison execute(UUID baselineId, UUID currentId) {
        List<TestRun> runs = queries.findForComparison(baselineId, currentId);
        return TestRunComparison.between(find(runs, baselineId), find(runs, currentId));
    }

    private static TestRun find(List<TestRun> runs, UUID id) {
        return runs.stream().filter(run -> run.id().equals(id)).findFirst()
                .orElseThrow(ApplicationException::runNotFound);
    }
}
