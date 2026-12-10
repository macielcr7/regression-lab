package dev.regressionlab.testmanagement.infra.api.controller.testrun;

import dev.regressionlab.testmanagement.application.usecase.testrun.RecordTestResultCommand;
import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import dev.regressionlab.testmanagement.infra.api.RequestValues;
import dev.regressionlab.testmanagement.infra.api.WriteHeaders;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record RecordTestResultRequest(@NotNull String status, String note, String defectUrl) {
    RecordTestResultCommand toCommand(UUID runId, UUID itemId, WriteHeaders.Precondition precondition) {
        ExecutionStatus result = RequestValues.enumeration(status, ExecutionStatus.class, "status");
        if (result == ExecutionStatus.PENDING) {
            throw DomainException.invalid("status", "Choose PASSED, FAILED or BLOCKED.");
        }
        return new RecordTestResultCommand(runId, itemId, result, note, defectUrl, precondition.tag(), precondition.revision());
    }
}
