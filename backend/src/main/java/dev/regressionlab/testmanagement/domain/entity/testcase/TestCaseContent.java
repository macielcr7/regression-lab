package dev.regressionlab.testmanagement.domain.entity.testcase;

import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.Text;
import java.util.ArrayList;
import java.util.List;

public record TestCaseContent(String title, List<String> steps, String expectedResult) {
    public TestCaseContent {
        title = Text.required(title, "title", 120);
        if (steps == null || steps.isEmpty() || steps.size() > 20) {
            throw DomainException.invalid("steps", "Provide between 1 and 20 steps.");
        }
        List<String> normalizedSteps = new ArrayList<>(steps.size());
        for (int index = 0; index < steps.size(); index++) {
            normalizedSteps.add(Text.required(steps.get(index), "steps[" + index + "]", 500));
        }
        steps = List.copyOf(normalizedSteps);
        expectedResult = Text.required(expectedResult, "expectedResult", 1000);
    }
}
