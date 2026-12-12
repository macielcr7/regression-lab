package dev.regressionlab.testmanagement.application.usecase.testrunimport;

import dev.regressionlab.testmanagement.application.query.PageRequest;
import dev.regressionlab.testmanagement.application.query.PageResult;
import dev.regressionlab.testmanagement.application.query.TestRunImportQueries;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry;
import java.util.UUID;

public final class ListTestRunImportEntriesUseCase {
    private final GetTestRunImportUseCase detail;
    private final TestRunImportQueries queries;

    public ListTestRunImportEntriesUseCase(GetTestRunImportUseCase detail, TestRunImportQueries queries) {
        this.detail = detail;
        this.queries = queries;
    }

    public PageResult<TestRunImportEntry> execute(UUID runId, UUID importId, TestRunImportEntry.Disposition filter,
                                                   PageRequest page) {
        var job = detail.execute(runId, importId);
        return queries.entries(job.id(), filter, page);
    }
}
