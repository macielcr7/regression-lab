package dev.regressionlab.testmanagement.application.usecase.testrunimport;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.query.TestRunImportQueries;
import dev.regressionlab.testmanagement.application.query.TestRunQueries;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImport;
import java.util.UUID;

public final class GetTestRunImportUseCase {
    private final TestRunQueries runs;
    private final TestRunImportQueries imports;

    public GetTestRunImportUseCase(TestRunQueries runs, TestRunImportQueries imports) {
        this.runs = runs;
        this.imports = imports;
    }

    public TestRunImport execute(UUID runId, UUID id) {
        if (!runs.exists(runId)) {
            throw ApplicationException.runNotFound();
        }
        return imports.find(runId, id).orElseThrow(ApplicationException::importNotFound);
    }
}
