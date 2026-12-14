package dev.regressionlab.testmanagement.domain.entity.testrun;

import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.Text;
import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGateEvaluation.Decision;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

public record TestRun(
        UUID id, String version, TestRunStatus status, Instant openedAt, Instant closedAt, List<TestRunItem> items,
        Decision qualityGateDecision, Long gateRevision, UUID gateBaselineId
) {
    public TestRun {
        items = List.copyOf(items);
    }

    public static TestRun open(String version, List<TestCase> cases, Instant now) {
        validateSelection(cases.stream().map(TestCase::id).toList());
        if (cases.stream().anyMatch(testCase -> testCase.status() == TestCaseStatus.ARCHIVED)) {
            throw DomainException.invalid("caseIds", "Select active cases.");
        }
        List<TestRunItem> items = IntStream.range(0, cases.size())
                .mapToObj(index -> TestRunItem.pending(cases.get(index), index + 1))
                .toList();
        return new TestRun(UUID.randomUUID(), normalizeVersion(version), TestRunStatus.OPEN, now, null, items, Decision.PENDING, 1L, null);
    }

    public static void validateSelection(List<UUID> caseIds) {
        if (caseIds == null || caseIds.isEmpty() || caseIds.size() > 50) {
            throw DomainException.invalid("caseIds", "Select between 1 and 50 cases.");
        }
        if (caseIds.stream().anyMatch(id -> id == null) || new HashSet<>(caseIds).size() != caseIds.size()) {
            throw DomainException.invalid("caseIds", "Select distinct case identifiers.");
        }
    }

    public static String normalizeVersion(String version) {
        return Text.required(version, "version", 64);
    }

    public record RecordedResult(TestRun run, TestRunAttempt attempt) {
    }

    public RecordedResult recordResult(UUID itemId, long expectedRevision, ExecutionStatus result, String note,
                                       String defectUrl, Instant now) {
        return record(itemId, expectedRevision, result, note, defectUrl, null, now);
    }

    public RecordedResult recordImportedResult(UUID itemId, long expectedRevision, ExecutionStatus result,
                                               String note, UUID importId, Instant now) {
        if (importId == null) {
            throw DomainException.invalid("importId", "An import ID is required.");
        }
        return record(itemId, expectedRevision, result, note, null, importId, now);
    }

    private RecordedResult record(UUID itemId, long expectedRevision, ExecutionStatus result, String note,
                                  String defectUrl, UUID importId, Instant now) {
        int index = IntStream.range(0, items.size())
                .filter(position -> items.get(position).id().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new DomainException(DomainException.Code.TEST_RUN_ITEM_NOT_FOUND,
                        "The item does not belong to this run."));
        if (status == TestRunStatus.CLOSED) {
            throw new DomainException(DomainException.Code.TEST_RUN_CLOSED, "The test run is closed.");
        }
        TestRunItem item = items.get(index);
        if (item.attemptCount() != expectedRevision) {
            throw DomainException.revisionConflict();
        }
        TestRunAttempt attempt = importId == null
                ? TestRunAttempt.record(itemId, item.attemptCount() + 1, result, note, defectUrl, now)
                : TestRunAttempt.imported(itemId, item.attemptCount() + 1, result, note, importId, now);
        List<TestRunItem> updatedItems = new ArrayList<>(items);
        updatedItems.set(index, item.withResult(attempt));
        return new RecordedResult(new TestRun(id, version, status, openedAt, closedAt, updatedItems, qualityGateDecision, gateRevision, gateBaselineId), attempt);
    }

    public TestRun close(Instant now) {
        if (status == TestRunStatus.CLOSED) {
            return this;
        }
        if (items.stream().anyMatch(item -> item.status() == ExecutionStatus.PENDING)) {
            throw new DomainException(DomainException.Code.TEST_RUN_PENDING_ITEMS, "Resolve all items before closing.");
        }
        return new TestRun(id, version, TestRunStatus.CLOSED, openedAt, now, items, Decision.PENDING, gateRevision, gateBaselineId);
    }

    public TestRun bind(long revision, UUID baselineId) {
        if (status != TestRunStatus.OPEN) throw new IllegalStateException("Only new runs may bind a policy.");
        return new TestRun(id, version, status, openedAt, closedAt, items, Decision.PENDING, revision, baselineId);
    }

    public TestRun decided(Decision decision) {
        if (status != TestRunStatus.CLOSED || qualityGateDecision != Decision.PENDING
                || (decision != Decision.PASSED && decision != Decision.FAILED)) {
            throw new IllegalStateException("A decision requires a newly closed run.");
        }
        return new TestRun(id, version, status, openedAt, closedAt, items, decision, gateRevision, gateBaselineId);
    }

    public TestRunSummary summary() {
        return TestRunSummary.from(items);
    }
}
