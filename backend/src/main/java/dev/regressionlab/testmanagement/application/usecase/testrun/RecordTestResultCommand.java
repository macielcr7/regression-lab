package dev.regressionlab.testmanagement.application.usecase.testrun;

import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import java.util.UUID;

public record RecordTestResultCommand(UUID runId, UUID itemId, ExecutionStatus status, String note) {
}
