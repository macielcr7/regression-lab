package dev.regressionlab.testmanagement.domain.entity.testrun;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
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
    void recordsIndependentAttemptsAndCloses() {
        TestRun open = TestRun.open("v1.2.0", List.of(FIRST), NOW);
        var itemId = open.items().getFirst().id();
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> open.close(NOW))
                .extracting(DomainException::code).isEqualTo(DomainException.Code.TEST_RUN_PENDING_ITEMS);
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> open.recordResult(itemId, 0, ExecutionStatus.FAILED, null, null, NOW))
                .extracting(DomainException::code).isEqualTo(DomainException.Code.RESULT_NOTE_REQUIRED);

        var failure = open.recordResult(itemId, 0, ExecutionStatus.FAILED, "Broken",
                "https://example.com/defeitos/42", NOW);
        TestRun failed = failure.run();
        assertThat(failure.attempt().number()).isEqualTo(1);
        assertThat(failure.attempt().defectUrl()).isEqualTo("https://example.com/defeitos/42");
        assertThat(failed.summary()).isEqualTo(new TestRunSummary(1, 0, 0, 1, 0));
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> failed.recordResult(itemId, 0, ExecutionStatus.FAILED, "Broken", null, NOW))
                .extracting(DomainException::code).isEqualTo(DomainException.Code.REVISION_CONFLICT);

        TestRun blocked = failed.recordResult(itemId, 1, ExecutionStatus.BLOCKED, "Waiting", null, NOW.plusSeconds(2)).run();
        assertThat(blocked.summary()).isEqualTo(new TestRunSummary(1, 0, 0, 0, 1));
        TestRun closed = blocked.close(NOW.plusSeconds(3));
        assertThat(closed.status()).isEqualTo(TestRunStatus.CLOSED);
        assertThat(closed.close(NOW.plusSeconds(4))).isSameAs(closed);
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> closed.recordResult(itemId, 2, ExecutionStatus.PASSED, null, null, NOW))
                .extracting(DomainException::code).isEqualTo(DomainException.Code.TEST_RUN_CLOSED);
    }

    @Test
    void recordsImportedAttemptsWithTheSameRevisionAndNoteRules() {
        TestRun open = TestRun.open("v1.2.0", List.of(FIRST), NOW);
        var item = open.items().getFirst();
        UUID importId = UUID.randomUUID();

        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> open.recordImportedResult(item.id(), 0, ExecutionStatus.FAILED, null,
                        importId, NOW))
                .extracting(DomainException::code).isEqualTo(DomainException.Code.RESULT_NOTE_REQUIRED);

        var imported = open.recordImportedResult(item.id(), 0, ExecutionStatus.FAILED, "Imported failure",
                importId, NOW);
        assertThat(imported.attempt().origin()).isEqualTo(TestRunAttempt.Origin.IMPORTED);
        assertThat(imported.attempt().importId()).isEqualTo(importId);
        assertThat(imported.attempt().number()).isOne();
        assertThat(imported.run().items().getFirst().attemptCount()).isOne();
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> imported.run().recordImportedResult(item.id(), 0, ExecutionStatus.PASSED,
                        null, importId, NOW.plusSeconds(1)))
                .extracting(DomainException::code).isEqualTo(DomainException.Code.REVISION_CONFLICT);
    }

    private static TestCase testCase(String title) {
        return TestCase.create(new TestCaseContent(title, List.of("Step"), "Okay"), NOW);
    }
}
