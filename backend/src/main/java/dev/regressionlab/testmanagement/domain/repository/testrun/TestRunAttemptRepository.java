package dev.regressionlab.testmanagement.domain.repository.testrun;

import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunAttempt;

public interface TestRunAttemptRepository {
    void save(TestRunAttempt attempt);
}
