package dev.regressionlab.testmanagement.infra.api.controller.testcase;

import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.AutomationReference;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonInclude;

public record TestCaseResponse(
        UUID id, String title, List<String> steps, String expectedResult,
        TestCaseStatus status, Instant createdAt, Instant updatedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) AutomationReference automationRef
) {
    static TestCaseResponse from(TestCase testCase) {
        var content = testCase.content();
        return new TestCaseResponse(testCase.id(), content.title(), content.steps(), content.expectedResult(),
                testCase.status(), testCase.createdAt(), testCase.updatedAt(), content.automationRef());
    }
}
