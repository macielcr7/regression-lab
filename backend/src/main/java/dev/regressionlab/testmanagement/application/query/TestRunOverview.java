package dev.regressionlab.testmanagement.application.query;

import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunSummary;
import java.time.Instant;
import java.util.UUID;

public record TestRunOverview(
        UUID id, String version, TestRunStatus status, Instant openedAt, Instant closedAt, TestRunSummary summary
) {
}
