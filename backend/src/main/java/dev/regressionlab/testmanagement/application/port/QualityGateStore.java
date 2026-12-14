package dev.regressionlab.testmanagement.application.port;

import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGateEvaluation;
import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGatePolicy;
import java.util.UUID;

public interface QualityGateStore {
    QualityGatePolicy current();
    QualityGatePolicy lockCurrent();
    QualityGatePolicy revision(long revision);
    boolean hasClosedRun();
    void publish(QualityGatePolicy policy);
    int activeImports(UUID runId);
    QualityGateEvaluation report(UUID runId);
    void save(QualityGateEvaluation evaluation);
}
