package dev.regressionlab.testmanagement.domain.entity.testrun;

import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.Text;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

public record TestRun(
        UUID id, String version, TestRunStatus status, Instant openedAt, Instant closedAt, List<TestRunItem> items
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
        return new TestRun(UUID.randomUUID(), normalizeVersion(version), TestRunStatus.OPEN, now, null, items);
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

    public TestRun recordResult(UUID itemId, ExecutionStatus result, String note, Instant now) {
        int index = IntStream.range(0, items.size())
                .filter(position -> items.get(position).id().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new DomainException(DomainException.Code.TEST_RUN_ITEM_NOT_FOUND,
                        "The item does not belong to this run."));
        if (status == TestRunStatus.CLOSED) {
            throw new DomainException(DomainException.Code.TEST_RUN_CLOSED, "The test run is closed.");
        }
        TestRunItem item = items.get(index);
        TestRunItem updated = item.record(result, note, now);
        if (item == updated) {
            return this;
        }
        List<TestRunItem> updatedItems = new ArrayList<>(items);
        updatedItems.set(index, updated);
        return new TestRun(id, version, status, openedAt, closedAt, updatedItems);
    }

    public TestRun close(Instant now) {
        if (status == TestRunStatus.CLOSED) {
            return this;
        }
        if (items.stream().anyMatch(item -> item.status() == ExecutionStatus.PENDING)) {
            throw new DomainException(DomainException.Code.TEST_RUN_PENDING_ITEMS, "Resolve all items before closing.");
        }
        return new TestRun(id, version, TestRunStatus.CLOSED, openedAt, now, items);
    }

    public TestRunSummary summary() {
        return TestRunSummary.from(items);
    }
}
