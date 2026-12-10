package dev.regressionlab.testmanagement.infra.api.controller.testcase;

import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record SaveTestCaseRequest(@NotNull String title, @NotNull List<String> steps, @NotNull String expectedResult) {
    TestCaseContent toContent() {
        return TestCaseContent.fromInput(title, steps, expectedResult);
    }
}
