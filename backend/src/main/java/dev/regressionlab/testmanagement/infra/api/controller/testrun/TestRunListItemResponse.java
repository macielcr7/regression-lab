package dev.regressionlab.testmanagement.infra.api.controller.testrun;

import dev.regressionlab.testmanagement.application.query.TestRunOverview;
import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGateEvaluation.Decision;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunSummary;
import java.time.Instant;
import java.util.UUID;

public record TestRunListItemResponse(
        UUID id, String version, TestRunStatus status, Instant openedAt, Instant closedAt, Decision qualityGateDecision, TestRunSummary summary
) {
    static TestRunListItemResponse from(TestRunOverview run) {
        return new TestRunListItemResponse(run.id(), run.version(), run.status(), run.openedAt(), run.closedAt(), run.qualityGateDecision(), run.summary());
    }
}
