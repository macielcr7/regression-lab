package dev.regressionlab.testmanagement.domain.entity.qualitygate;

import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunSummary;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record QualityGateEvaluation(UUID runId, Phase phase, Decision decision, Instant evaluatedAt,
                                    QualityGatePolicy policy, UUID baselineId, TestRunSummary summary,
                                    Integer activeImports, Integer comparableCount, List<UUID> regressionCaseIds,
                                    List<Rule> rules) {
    public enum Phase { PREVIEW, FINAL, LEGACY }
    public enum Decision { PENDING, PASSED, FAILED, NOT_EVALUATED }
    public enum Code { PENDING_ITEMS, ACTIVE_IMPORTS, PASS_RATE, BLOCKED, REGRESSIONS }
    public enum Status { PASSED, FAILED, NOT_APPLICABLE }
    public enum Reason { ABOVE_LIMIT, BELOW_MINIMUM, NO_CONCLUSIVE_RESULTS, NO_BASELINE, NO_COMPARABLE_CASES }
    public record Rule(Code code, Status status, Double observed, int limit, Reason reason) {}

    public QualityGateEvaluation {
        regressionCaseIds = List.copyOf(regressionCaseIds);
        rules = List.copyOf(rules);
    }

    public static QualityGateEvaluation legacy(TestRun run) {
        return new QualityGateEvaluation(run.id(), Phase.LEGACY, Decision.NOT_EVALUATED, null, null, null,
                run.summary(), null, null, List.of(), List.of());
    }
}
