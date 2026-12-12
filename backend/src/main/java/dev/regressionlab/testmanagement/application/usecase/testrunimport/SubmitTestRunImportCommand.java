package dev.regressionlab.testmanagement.application.usecase.testrunimport;

import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.Text;
import java.util.UUID;

public record SubmitTestRunImportCommand(UUID runId, String fileName, String buildUrl, byte[] xml) {
    public static final int MAX_FILE_BYTES = 5 * 1024 * 1024;

    public SubmitTestRunImportCommand {
        if (xml == null || xml.length == 0 || xml.length > MAX_FILE_BYTES) {
            throw DomainException.invalid("file", "Choose one nonempty JUnit XML file of up to 5 MiB.");
        }
        String name = fileName == null ? "" : fileName.replace('\\', '/');
        String simpleName = name.substring(name.lastIndexOf('/') + 1);
        if (simpleName.codePoints().anyMatch(Character::isISOControl)) {
            throw DomainException.invalid("file", "Use a file name without control characters.");
        }
        fileName = simpleName.isBlank() ? "report.xml" : Text.required(simpleName, "file", 255);
        buildUrl = Text.httpUrl(buildUrl, "buildUrl");
    }
}
