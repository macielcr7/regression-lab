package dev.regressionlab.testmanagement.application.usecase.testcase;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.query.TestCaseQueries;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import java.util.UUID;

public final class GetTestCaseUseCase {
    private final TestCaseQueries queries;

    public GetTestCaseUseCase(TestCaseQueries queries) {
        this.queries = queries;
    }

    public TestCase execute(UUID id) {
        return queries.findById(id).orElseThrow(ApplicationException::caseNotFound);
    }
}
