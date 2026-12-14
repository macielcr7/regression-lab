package dev.regressionlab.testmanagement.domain.entity.qualitygate;

import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGateEvaluation.*;
import dev.regressionlab.testmanagement.domain.entity.testrun.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class QualityGateEvaluator {
    private QualityGateEvaluator() {}

    public static QualityGateEvaluation evaluate(TestRun run, TestRun baseline, QualityGatePolicy policy,
                                                 int activeImports, Instant now) {
        var summary = run.summary();
        var pairs = baseline == null ? List.<TestRunComparison.Entry>of()
                : TestRunComparison.between(baseline, run).entries().stream().filter(entry -> switch (entry.change()) {
                    case STABLE, STILL_FAILING, REGRESSION, RECOVERED -> true;
                    default -> false;
                }).toList();
        List<UUID> regressions = pairs.stream().filter(e -> e.change() == TestRunComparison.Change.REGRESSION)
                .map(TestRunComparison.Entry::caseId).toList();
        int limit = policy.maxRegressions();
        Rule comparison;
        if (baseline == null) {
            comparison = new Rule(Code.REGRESSIONS, policy.requireBaseline() ? Status.FAILED : Status.NOT_APPLICABLE,
                    null, limit, Reason.NO_BASELINE);
        } else if (pairs.isEmpty()) {
            comparison = new Rule(Code.REGRESSIONS, Status.FAILED, null, limit, Reason.NO_COMPARABLE_CASES);
        } else {
            comparison = maximum(Code.REGRESSIONS, regressions.size(), limit);
        }
        List<Rule> rules = List.of(maximum(Code.PENDING_ITEMS, summary.pending(), 0),
                maximum(Code.ACTIVE_IMPORTS, activeImports, 0), rate(summary, policy.minPassPercent()),
                maximum(Code.BLOCKED, summary.blocked(), policy.maxBlocked()), comparison);
        boolean closed = run.status() == TestRunStatus.CLOSED;
        boolean failed = rules.stream().anyMatch(r -> r.status() == Status.FAILED);
        Decision decision = !closed ? Decision.PENDING : failed ? Decision.FAILED : Decision.PASSED;
        return new QualityGateEvaluation(run.id(), closed ? Phase.FINAL : Phase.PREVIEW, decision,
                closed ? run.closedAt() : now, policy, baseline == null ? null : baseline.id(), summary,
                activeImports, baseline == null ? null : pairs.size(), regressions, rules);
    }

    private static Rule rate(TestRunSummary summary, int minimum) {
        int total = summary.passed() + summary.failed();
        if (total == 0) return new Rule(Code.PASS_RATE, Status.FAILED, null, minimum, Reason.NO_CONCLUSIVE_RESULTS);
        boolean ok = summary.passed() * 100 >= total * minimum;
        return new Rule(Code.PASS_RATE, ok ? Status.PASSED : Status.FAILED,
                100.0 * summary.passed() / total, minimum, ok ? null : Reason.BELOW_MINIMUM);
    }

    private static Rule maximum(Code code, int count, int limit) {
        return new Rule(code, count <= limit ? Status.PASSED : Status.FAILED,
                (double) count, limit, count <= limit ? null : Reason.ABOVE_LIMIT);
    }
}
