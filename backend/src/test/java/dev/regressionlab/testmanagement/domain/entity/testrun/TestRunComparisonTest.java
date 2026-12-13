package dev.regressionlab.testmanagement.domain.entity.testrun;

import static org.assertj.core.api.Assertions.assertThat;

import dev.regressionlab.testmanagement.domain.entity.testcase.AutomationReference;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunComparison.Change;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunComparison.SnapshotField;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TestRunComparisonTest {
    private static final Instant NOW = Instant.parse("2026-01-15T13:00:00Z");
    private static final TestCase CASE = TestCase.create(new TestCaseContent("Same title", List.of("Step"), "OK"), NOW);

    @ParameterizedTest
    @CsvSource({
            "PASSED, FAILED, REGRESSION",
            "FAILED, PASSED, RECOVERED",
            "PASSED, PASSED, STABLE",
            "FAILED, FAILED, STILL_FAILING",
            "BLOCKED, PASSED, INCONCLUSIVE",
            "PENDING, FAILED, INCONCLUSIVE",
            "PASSED, BLOCKED, INCONCLUSIVE",
            "FAILED, PENDING, INCONCLUSIVE"
    })
    void comparesOnlyConclusiveResults(ExecutionStatus before, ExecutionStatus after, Change expected) {
        var comparison = TestRunComparison.between(run(CASE, before), run(CASE, after));
        assertThat(comparison.entries()).extracting(TestRunComparison.Entry::change).containsExactly(expected);
    }

    @Test
    void treatsAChangedAutomationReferenceAsASpecificationChange() {
        var changed = CASE.edit(CASE.content().withAutomationRef(new AutomationReference("Cart", "empty")), 1, NOW);
        var comparison = TestRunComparison.between(run(CASE, ExecutionStatus.PASSED), run(changed, ExecutionStatus.FAILED));
        assertThat(comparison.entries().getFirst().change()).isEqualTo(Change.MODIFIED);
        assertThat(comparison.entries().getFirst().changedFields()).containsExactly(SnapshotField.AUTOMATION_REF);
    }

    @Test
    void listsAllChangedInstructionsBeforeComparingResults() {
        var edited = CASE.edit(new TestCaseContent("New title", List.of("New step"), "New outcome"), 1, NOW);
        var comparison = TestRunComparison.between(run(CASE, ExecutionStatus.PASSED), run(edited, ExecutionStatus.FAILED));
        var entry = comparison.entries().getFirst();
        assertThat(entry.change()).isEqualTo(Change.MODIFIED);
        assertThat(entry.changedFields())
                .containsExactly(SnapshotField.TITLE, SnapshotField.STEPS, SnapshotField.EXPECTED_RESULT);
    }

    @Test
    void keepsDistinctCasesWithIdenticalTitlesInStableOrder() {
        var other = TestCase.create(CASE.content(), NOW);
        var comparison = TestRunComparison.between(run(CASE, ExecutionStatus.PASSED), run(other, ExecutionStatus.FAILED));
        assertThat(comparison.entries()).extracting(TestRunComparison.Entry::caseId).containsExactly(other.id(), CASE.id());
        assertThat(comparison.entries()).extracting(TestRunComparison.Entry::change)
                .containsExactly(Change.ADDED, Change.REMOVED);
    }

    private TestRun run(TestCase testCase, ExecutionStatus status) {
        TestRun run = TestRun.open("same-version", List.of(testCase), NOW);
        if (status == ExecutionStatus.PENDING) {
            return run;
        }
        return run.recordImportedResult(run.items().getFirst().id(), 0, status, "Observation", UUID.randomUUID(), NOW).run();
    }
}
