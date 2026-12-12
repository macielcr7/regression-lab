package dev.regressionlab.testmanagement.domain.entity.testcase;

import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.Text;
import java.util.ArrayList;
import java.util.List;

public record TestCaseContent(String title, List<String> steps, String expectedResult,
                              AutomationReference automationRef) {
    public TestCaseContent {
        steps = List.copyOf(steps);
    }

    public TestCaseContent(String title, List<String> steps, String expectedResult) {
        this(title, steps, expectedResult, null);
    }

    public static TestCaseContent fromInput(String title, List<String> steps, String expectedResult) {
        return fromInput(title, steps, expectedResult, null);
    }

    public static TestCaseContent fromInput(String title, List<String> steps, String expectedResult,
                                            AutomationReference automationRef) {
        String normalizedTitle = Text.required(title, "title", 120);
        if (steps == null || steps.isEmpty() || steps.size() > 20) {
            throw DomainException.invalid("steps", "Provide between 1 and 20 steps.");
        }
        List<String> normalizedSteps = new ArrayList<>(steps.size());
        for (int index = 0; index < steps.size(); index++) {
            normalizedSteps.add(Text.required(steps.get(index), "steps[" + index + "]", 500));
        }
        return new TestCaseContent(normalizedTitle, normalizedSteps,
                Text.required(expectedResult, "expectedResult", 1000), automationRef);
    }

    public TestCaseContent withAutomationRef(AutomationReference automationRef) {
        return new TestCaseContent(title, steps, expectedResult, automationRef);
    }
}
