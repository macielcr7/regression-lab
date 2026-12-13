package dev.regressionlab.testmanagement.domain.entity.testrun;

import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public record TestRunComparison(TestRun baseline, TestRun current, List<Entry> entries) {
    public enum Change {
        REGRESSION, RECOVERED, STILL_FAILING, STABLE, INCONCLUSIVE, MODIFIED, ADDED, REMOVED
    }

    public enum SnapshotField {
        TITLE, STEPS, EXPECTED_RESULT, AUTOMATION_REF
    }

    public record Entry(UUID caseId, Change change, List<SnapshotField> changedFields,
                        TestRunItem baseline, TestRunItem current) {
        public Entry {
            changedFields = List.copyOf(changedFields);
        }
    }

    public TestRunComparison {
        entries = List.copyOf(entries);
    }

    public static TestRunComparison between(TestRun baseline, TestRun current) {
        if (baseline.id().equals(current.id())) {
            throw DomainException.invalid("baselineId", "Choose two distinct test runs.");
        }
        Map<UUID, TestRunItem> previous = new LinkedHashMap<>();
        baseline.items().forEach(item -> previous.put(item.caseId(), item));
        List<Entry> entries = new ArrayList<>();
        for (TestRunItem item : current.items()) {
            TestRunItem before = previous.remove(item.caseId());
            entries.add(compare(before, item));
        }
        previous.forEach((id, item) -> entries.add(new Entry(id, Change.REMOVED, List.of(), item, null)));
        return new TestRunComparison(baseline, current, entries);
    }

    private static Entry compare(TestRunItem before, TestRunItem after) {
        if (before == null) {
            return new Entry(after.caseId(), Change.ADDED, List.of(), null, after);
        }
        var fields = differences(before.snapshot(), after.snapshot());
        Change change = fields.isEmpty() ? classify(before.status(), after.status()) : Change.MODIFIED;
        return new Entry(after.caseId(), change, fields, before, after);
    }

    private static List<SnapshotField> differences(TestCaseContent before, TestCaseContent after) {
        List<SnapshotField> fields = new ArrayList<>();
        if (!before.title().equals(after.title())) {
            fields.add(SnapshotField.TITLE);
        }
        if (!before.steps().equals(after.steps())) {
            fields.add(SnapshotField.STEPS);
        }
        if (!before.expectedResult().equals(after.expectedResult())) {
            fields.add(SnapshotField.EXPECTED_RESULT);
        }
        if (!Objects.equals(before.automationRef(), after.automationRef())) {
            fields.add(SnapshotField.AUTOMATION_REF);
        }
        return fields;
    }

    private static Change classify(ExecutionStatus before, ExecutionStatus after) {
        if (inconclusive(before) || inconclusive(after)) {
            return Change.INCONCLUSIVE;
        }
        if (before == ExecutionStatus.FAILED) {
            return after == ExecutionStatus.PASSED ? Change.RECOVERED : Change.STILL_FAILING;
        }
        return after == ExecutionStatus.FAILED ? Change.REGRESSION : Change.STABLE;
    }

    private static boolean inconclusive(ExecutionStatus result) {
        return result == ExecutionStatus.PENDING || result == ExecutionStatus.BLOCKED;
    }
}
