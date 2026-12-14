package dev.regressionlab.testmanagement.domain.entity.qualitygate;

import static org.assertj.core.api.Assertions.assertThat;

import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGateEvaluation.*;
import dev.regressionlab.testmanagement.domain.entity.testcase.*;
import dev.regressionlab.testmanagement.domain.entity.testrun.*;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class QualityGateEvaluatorTest {
    private static final Instant NOW = Instant.parse("2026-01-15T13:00:00Z");
    private static final QualityGatePolicy POLICY = new QualityGatePolicy(1, 95, 0, 0, false);
    private final List<TestCase> cases = IntStream.range(0, 20).mapToObj(i ->
            TestCase.create(new TestCaseContent("Case " + i, List.of("Step"), "OK"), NOW)).toList();

    private TestRun finished(List<TestCase> selection, ExecutionStatus first, int failures) {
        var run = TestRun.open("candidate", selection, NOW);
        for (var item : run.items()) {
            var status = item.position() == 1 ? first : item.position() > selection.size() - failures
                    ? ExecutionStatus.FAILED : ExecutionStatus.PASSED;
            run = run.recordResult(item.id(), 0, status, "Sample", null, NOW).run();
        }
        return run.close(NOW);
    }

    @Test
    void comparesBeforeRoundingAndDetectsRegressionDespiteEqualPercentages() {
        var base = finished(cases, ExecutionStatus.FAILED, 0);
        var candidate = finished(cases, ExecutionStatus.PASSED, 1);
        var report = QualityGateEvaluator.evaluate(candidate, base, POLICY, 0, NOW);
        assertThat(report.comparableCount()).isEqualTo(20);
        assertThat(report.regressionCaseIds()).containsExactly(cases.getLast().id());
        assertThat(report.rules()).filteredOn(rule -> rule.status() == Status.FAILED)
                .extracting(Rule::code).containsExactly(Code.REGRESSIONS);
        assertThat(report.decision()).isEqualTo(Decision.FAILED);
        assertThat(QualityGateEvaluator.evaluate(candidate, null, POLICY, 0, NOW).decision()).isEqualTo(Decision.PASSED);
        var below = finished(cases, ExecutionStatus.PASSED, 2);
        assertThat(QualityGateEvaluator.evaluate(below, null, POLICY, 0, NOW).decision()).isEqualTo(Decision.FAILED);
    }

    @Test
    void distinguishesBlockedOnlyAndNonComparableFromOptionalReference() {
        var blocked = finished(cases.subList(0, 1), ExecutionStatus.BLOCKED, 0);
        var base = finished(cases.subList(1, 2), ExecutionStatus.PASSED, 0);
        var report = QualityGateEvaluator.evaluate(blocked, base, POLICY, 0, NOW);
        assertThat(report.rules()).extracting(Rule::reason)
                .contains(Reason.NO_COMPARABLE_CASES, Reason.NO_CONCLUSIVE_RESULTS, Reason.ABOVE_LIMIT);
        var partial = finished(cases, ExecutionStatus.BLOCKED, 0);
        assertThat(QualityGateEvaluator.evaluate(partial, null, POLICY, 0, NOW).rules())
                .contains(new Rule(Code.PASS_RATE, Status.PASSED, 100.0, 95, null),
                        new Rule(Code.BLOCKED, Status.FAILED, 1.0, 0, Reason.ABOVE_LIMIT));
    }

    @Test
    void separatesPreviewFromClosingWithActiveImports() {
        var open = TestRun.open("run", cases, NOW);
        assertThat(QualityGateEvaluator.evaluate(open, null, POLICY, 0, NOW).decision()).isEqualTo(Decision.PENDING);
        var run = finished(cases, ExecutionStatus.PASSED, 0);
        assertThat(QualityGateEvaluator.evaluate(run, null, POLICY, 1, NOW).decision()).isEqualTo(Decision.FAILED);
    }
}
