package dev.regressionlab.testmanagement.infra.api.controller.testcase;

import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public final class SaveTestCaseRequest {
    @NotNull
    private String title;
    @NotNull
    private List<String> steps;
    @NotNull
    private String expectedResult;
    private AutomationReferenceInput automationRef;
    private boolean automationRefProvided;

    public SaveTestCaseRequest() {
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public void setSteps(List<String> steps) {
        this.steps = steps;
    }

    public void setExpectedResult(String expectedResult) {
        this.expectedResult = expectedResult;
    }

    @JsonSetter(value = "automationRef", nulls = Nulls.SET)
    public void setAutomationRef(AutomationReferenceInput automationRef) {
        this.automationRef = automationRef;
        automationRefProvided = true;
    }

    TestCaseContent toContent() {
        var reference = automationRef == null ? null : automationRef.toDomain();
        return TestCaseContent.fromInput(title, steps, expectedResult, reference);
    }

    boolean automationRefProvided() {
        return automationRefProvided;
    }

    public record AutomationReferenceInput(String className, String testName) {
        dev.regressionlab.testmanagement.domain.entity.testcase.AutomationReference toDomain() {
            return new dev.regressionlab.testmanagement.domain.entity.testcase.AutomationReference(className, testName);
        }
    }
}
