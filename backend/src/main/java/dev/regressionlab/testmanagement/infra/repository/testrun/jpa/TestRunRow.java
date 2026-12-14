package dev.regressionlab.testmanagement.infra.repository.testrun.jpa;

import dev.regressionlab.testmanagement.application.query.TestRunOverview;
import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGateEvaluation.Decision;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunSummary;
import java.time.Instant;
import java.util.UUID;

record TestRunRow(
        UUID id, String version, TestRunStatus status, Instant openedAt, Instant closedAt, Decision qualityGateDecision,
        Long total, Long pending, Long passed, Long failed, Long blocked
) {
    TestRunOverview toOverview() {
        return new TestRunOverview(id, version, status, openedAt, closedAt, qualityGateDecision,
                new TestRunSummary(total.intValue(), pending.intValue(), passed.intValue(), failed.intValue(), blocked.intValue()));
    }
}
