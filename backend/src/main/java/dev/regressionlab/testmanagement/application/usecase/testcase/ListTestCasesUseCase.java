package dev.regressionlab.testmanagement.application.usecase.testcase;

import dev.regressionlab.testmanagement.application.query.PageRequest;
import dev.regressionlab.testmanagement.application.query.PageResult;
import dev.regressionlab.testmanagement.application.query.TestCaseQueries;
import dev.regressionlab.testmanagement.domain.Text;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseStatus;

public final class ListTestCasesUseCase {
    private final TestCaseQueries queries;

    public ListTestCasesUseCase(TestCaseQueries queries) {
        this.queries = queries;
    }

    public PageResult<TestCase> execute(TestCaseStatus status, String search, PageRequest page) {
        return queries.list(status, Text.optional(search, "q", 120), page);
    }
}
