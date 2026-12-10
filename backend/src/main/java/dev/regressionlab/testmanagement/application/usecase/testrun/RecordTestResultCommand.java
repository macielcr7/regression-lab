package dev.regressionlab.testmanagement.application.usecase.testrun;

import dev.regressionlab.testmanagement.domain.Text;
import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import java.util.UUID;

public record RecordTestResultCommand(
        UUID runId, UUID itemId, ExecutionStatus status, String note, String defectUrl,
        String originalTag, long expectedRevision
) {
    public RecordTestResultCommand {
        note = Text.optional(note, "note", 1000);
        defectUrl = Text.defectUrl(defectUrl);
    }
}
