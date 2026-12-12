package dev.regressionlab.testmanagement.application.usecase.testrunimport;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.query.PageRequest;
import dev.regressionlab.testmanagement.application.query.PageResult;
import dev.regressionlab.testmanagement.application.query.TestRunImportQueries;
import dev.regressionlab.testmanagement.application.query.TestRunQueries;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImport;
import java.util.UUID;

public final class ListTestRunImportsUseCase {
    private final TestRunQueries runs;
    private final TestRunImportQueries imports;

    public ListTestRunImportsUseCase(TestRunQueries runs, TestRunImportQueries imports) {
        this.runs = runs;
        this.imports = imports;
    }

    public PageResult<TestRunImport> execute(UUID runId, PageRequest page) {
        if (!runs.exists(runId)) {
            throw ApplicationException.runNotFound();
        }
        return imports.list(runId, page);
    }
}
