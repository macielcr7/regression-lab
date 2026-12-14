package dev.regressionlab.testmanagement.application.usecase.qualitygate;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.port.QualityGateStore;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import dev.regressionlab.testmanagement.application.query.TestRunQueries;
import dev.regressionlab.testmanagement.domain.entity.qualitygate.*;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import java.time.Clock;
import java.util.UUID;

public final class GetQualityGateUseCase {
    private final QualityGateStore store;
    private final TestRunQueries runs;
    private final TransactionRunner transactions;
    private final Clock clock;

    public GetQualityGateUseCase(QualityGateStore store, TestRunQueries runs, TransactionRunner transactions, Clock clock) {
        this.store = store;
        this.runs = runs;
        this.transactions = transactions;
        this.clock = clock;
    }

    public QualityGatePolicy policy() {
        return store.current();
    }

    public QualityGateEvaluation execute(UUID id) {
        return transactions.snapshot(() -> {
            TestRun run = runs.findById(id).orElseThrow(ApplicationException::runNotFound);
            return switch (run.qualityGateDecision()) {
                case NOT_EVALUATED -> QualityGateEvaluation.legacy(run);
                case PASSED, FAILED -> store.report(id);
                case PENDING -> evaluate(run);
            };
        });
    }

    public QualityGateEvaluation evaluate(TestRun run) {
        TestRun baseline = run.gateBaselineId() == null ? null :
                runs.findById(run.gateBaselineId()).orElseThrow(ApplicationException::runNotFound);
        return QualityGateEvaluator.evaluate(run, baseline, store.revision(run.gateRevision()),
                store.activeImports(run.id()), clock.instant());
    }
}
