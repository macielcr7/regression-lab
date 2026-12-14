package dev.regressionlab.testmanagement.infra.api.controller.testrun;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGateEvaluation.Decision;
import dev.regressionlab.testmanagement.domain.entity.testcase.AutomationReference;
import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunItem;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunSummary;
import dev.regressionlab.testmanagement.infra.api.WriteHeaders;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TestRunResponse(
        UUID id, String version, TestRunStatus status, Instant openedAt, Instant closedAt, Decision qualityGateDecision,
        TestRunSummary summary, List<Item> items
) {
    static TestRunResponse from(TestRun run) {
        return new TestRunResponse(run.id(), run.version(), run.status(), run.openedAt(), run.closedAt(), run.qualityGateDecision(),
                run.summary(), run.items().stream().map(Item::from).toList());
    }

    public record Item(
            UUID id, UUID caseId, int position, String title, List<String> steps, String expectedResult,
            ExecutionStatus status, String note, Instant recordedAt, int attemptCount, String resultEtag,
            @JsonInclude(JsonInclude.Include.NON_NULL) AutomationReference automationRef
    ) {
        static Item from(TestRunItem item) {
            var snapshot = item.snapshot();
            return new Item(item.id(), item.caseId(), item.position(), snapshot.title(), snapshot.steps(),
                    snapshot.expectedResult(), item.status(), item.note(), item.recordedAt(), item.attemptCount(),
                    WriteHeaders.resultTag(item.id(), item.attemptCount()), item.automationRef());
        }
    }
}
