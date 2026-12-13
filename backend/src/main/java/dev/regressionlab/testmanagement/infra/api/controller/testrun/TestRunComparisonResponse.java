package dev.regressionlab.testmanagement.infra.api.controller.testrun;

import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunComparison;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunItem;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TestRunComparisonResponse(Run baseline, Run current, List<Entry> entries) {
    static TestRunComparisonResponse from(TestRunComparison comparison) {
        return new TestRunComparisonResponse(Run.from(comparison.baseline()), Run.from(comparison.current()),
                comparison.entries().stream().map(Entry::from).toList());
    }

    public record Run(UUID id, String version, TestRunStatus status, Instant openedAt) {
        static Run from(TestRun run) {
            return new Run(run.id(), run.version(), run.status(), run.openedAt());
        }
    }

    public record Entry(UUID caseId, TestRunComparison.Change change, List<TestRunComparison.SnapshotField> changedFields,
                        Item baseline, Item current) {
        static Entry from(TestRunComparison.Entry entry) {
            return new Entry(entry.caseId(), entry.change(), entry.changedFields(),
                    Item.from(entry.baseline()), Item.from(entry.current()));
        }
    }

    public record Item(UUID itemId, String title, ExecutionStatus status, int attemptCount, String note) {
        static Item from(TestRunItem item) {
            return item == null ? null : new Item(item.id(), item.snapshot().title(), item.status(),
                    item.attemptCount(), item.note());
        }
    }
}
