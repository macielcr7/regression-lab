package dev.regressionlab.testmanagement.application.query;

import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseStatus;
import java.util.Optional;
import java.util.UUID;

public interface TestCaseQueries {
    PageResult<TestCase> list(TestCaseStatus status, String search, PageRequest page);

    Optional<TestCase> findById(UUID id);
}
