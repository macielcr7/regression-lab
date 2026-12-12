package dev.regressionlab.testmanagement.application.query;

import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImport;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry;
import java.util.Optional;
import java.util.UUID;

public interface TestRunImportQueries {
    PageResult<TestRunImport> list(UUID runId, PageRequest page);

    Optional<TestRunImport> find(UUID runId, UUID id);

    PageResult<TestRunImportEntry> entries(UUID importId, TestRunImportEntry.Disposition filter, PageRequest page);
}
