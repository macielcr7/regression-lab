package dev.regressionlab.testmanagement.domain.repository.testrun;

import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import java.util.Optional;
import java.util.UUID;

public interface TestRunRepository {
    Optional<TestRun> findByIdForUpdate(UUID id);

    void save(TestRun run);
}
