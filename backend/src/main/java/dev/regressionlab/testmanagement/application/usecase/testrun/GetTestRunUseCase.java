package dev.regressionlab.testmanagement.application.usecase.testrun;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.query.TestRunQueries;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import java.util.UUID;

public final class GetTestRunUseCase {
    private final TestRunQueries queries;

    public GetTestRunUseCase(TestRunQueries queries) {
        this.queries = queries;
    }

    public TestRun execute(UUID id) {
        return queries.findById(id).orElseThrow(ApplicationException::runNotFound);
    }
}
