package dev.regressionlab.testmanagement.application.usecase.testrun;

import dev.regressionlab.testmanagement.application.query.PageRequest;
import dev.regressionlab.testmanagement.application.query.PageResult;
import dev.regressionlab.testmanagement.application.query.TestRunOverview;
import dev.regressionlab.testmanagement.application.query.TestRunQueries;
import dev.regressionlab.testmanagement.domain.Text;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;

public final class ListTestRunsUseCase {
    private final TestRunQueries queries;

    public ListTestRunsUseCase(TestRunQueries queries) {
        this.queries = queries;
    }

    public PageResult<TestRunOverview> execute(TestRunStatus status, String search, PageRequest page) {
        return queries.list(status, Text.optional(search, "q", 120), page);
    }
}
