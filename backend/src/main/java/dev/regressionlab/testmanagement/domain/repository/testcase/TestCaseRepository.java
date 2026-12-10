package dev.regressionlab.testmanagement.domain.repository.testcase;

import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TestCaseRepository {
    Optional<TestCase> findByIdForUpdate(UUID id);

    List<TestCase> findAllByIdForUpdate(List<UUID> ids);

    void save(TestCase testCase);
}
