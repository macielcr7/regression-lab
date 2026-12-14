package dev.regressionlab.testmanagement.application.usecase.qualitygate;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.port.QualityGateStore;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGatePolicy;

public final class UpdateQualityGatePolicyUseCase {
    private final QualityGateStore store;
    private final TransactionRunner transactions;

    public UpdateQualityGatePolicyUseCase(QualityGateStore store, TransactionRunner transactions) {
        this.store = store;
        this.transactions = transactions;
    }

    public QualityGatePolicy execute(QualityGatePolicy change) {
        return transactions.execute(() -> {
            QualityGatePolicy current = store.lockCurrent();
            if (current.revision() != change.revision()) throw DomainException.revisionConflict();
            if (current.equals(change)) return current;
            if (change.requireBaseline() && !store.hasClosedRun()) {
                throw ApplicationException.baseline(ApplicationException.Code.GATE_BASELINE_UNAVAILABLE);
            }
            var next = change.next();
            store.publish(next);
            return next;
        });
    }
}
