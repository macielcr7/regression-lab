package dev.regressionlab.testmanagement.domain.entity.testrun;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class TestRunTest {
    private static final Instant NOW = Instant.parse("2026-01-15T13:00:00Z");
    private static final TestCase FIRST = testCase("First");
    private static final TestCase SECOND = testCase("Second");

    @Test
    void opensWithOrderedCopiesAndRejectsDuplicateCases() {
        TestRun run = TestRun.open("  v1.2.0  ", List.of(SECOND, FIRST), NOW);
        assertThat(run.version()).isEqualTo("v1.2.0");
        assertThat(run.items()).extracting(TestRunItem::caseId).containsExactly(SECOND.id(), FIRST.id());
        assertThat(run.items()).extracting(TestRunItem::position).containsExactly(1, 2);
        assertThat(run.items().getFirst().snapshot()).isEqualTo(SECOND.content());
        assertThat(run.summary()).isEqualTo(new TestRunSummary(2, 2, 0, 0, 0));
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> TestRun.open("v1", List.of(FIRST, FIRST), NOW))
                .extracting(DomainException::field).isEqualTo("caseIds");
    }

    @Test
    void recordsCorrectsAndClosesWithAStableHistory() {
        TestRun open = TestRun.open("v1.2.0", List.of(FIRST), NOW);
        var itemId = open.items().getFirst().id();
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> open.close(NOW))
                .extracting(DomainException::code).isEqualTo(DomainException.Code.TEST_RUN_PENDING_ITEMS);
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> open.recordResult(itemId, ExecutionStatus.FAILED, "  ", NOW))
                .extracting(DomainException::code).isEqualTo(DomainException.Code.RESULT_NOTE_REQUIRED);

        TestRun failed = open.recordResult(itemId, ExecutionStatus.FAILED, "  Broken  ", NOW);
        assertThat(failed.summary()).isEqualTo(new TestRunSummary(1, 0, 0, 1, 0));
        assertThat(failed.recordResult(itemId, ExecutionStatus.FAILED, "Broken", NOW.plusSeconds(1))).isSameAs(failed);

        TestRun blocked = failed.recordResult(itemId, ExecutionStatus.BLOCKED, "Waiting", NOW.plusSeconds(2));
        assertThat(blocked.summary()).isEqualTo(new TestRunSummary(1, 0, 0, 0, 1));
        TestRun closed = blocked.close(NOW.plusSeconds(3));
        assertThat(closed.status()).isEqualTo(TestRunStatus.CLOSED);
        assertThat(closed.close(NOW.plusSeconds(4))).isSameAs(closed);
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> closed.recordResult(itemId, ExecutionStatus.PASSED, null, NOW))
                .extracting(DomainException::code).isEqualTo(DomainException.Code.TEST_RUN_CLOSED);
    }

    private static TestCase testCase(String title) {
        return TestCase.create(new TestCaseContent(title, List.of("Step"), "Okay"), NOW);
    }
}
