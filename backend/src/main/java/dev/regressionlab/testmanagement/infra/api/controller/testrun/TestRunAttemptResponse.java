package dev.regressionlab.testmanagement.infra.api.controller.testrun;

import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunAttempt;
import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonInclude;

public record TestRunAttemptResponse(
        UUID id, int number, ExecutionStatus status, String note, String defectUrl,
        Instant recordedAt, TestRunAttempt.Origin origin,
        @JsonInclude(JsonInclude.Include.NON_NULL) UUID importId
) {
    static TestRunAttemptResponse from(TestRunAttempt attempt) {
        return new TestRunAttemptResponse(attempt.id(), attempt.number(), attempt.status(), attempt.note(),
                attempt.defectUrl(), attempt.recordedAt(), attempt.origin(), attempt.importId());
    }
}
