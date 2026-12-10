package dev.regressionlab.testmanagement.domain.entity.testcase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import dev.regressionlab.testmanagement.domain.DomainException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class TestCaseTest {
    private static final Instant NOW = Instant.parse("2026-01-15T12:00:00Z");

    @Test
    void validatesUnicodeLengthAndNormalizesOnlyTheEdges() {
        String title = "🙌".repeat(120);
        TestCaseContent content = TestCaseContent.fromInput(title, List.of("  First   step  "), " Okay ");
        assertThat(content.title()).isEqualTo(title);
        assertThat(content.steps()).containsExactly("First   step");
        assertThat(content.expectedResult()).isEqualTo("Okay");
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> TestCaseContent.fromInput(title + " ", List.of("Step"), "Okay"))
                .extracting(DomainException::field).isEqualTo("title");
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> TestCaseContent.fromInput("Title", List.of("   "), "Okay"))
                .extracting(DomainException::field).isEqualTo("steps[0]");
    }

    @Test
    void archivedCasesCanBeReadAndRepeatedArchivalKeepsTheTimestamp() {
        TestCaseContent content = new TestCaseContent("Case", List.of("Step"), "Okay");
        TestCase created = TestCase.create(content, NOW);
        TestCase archived = created.archive(1, NOW.plusSeconds(1));

        assertThat(archived.status()).isEqualTo(TestCaseStatus.ARCHIVED);
        assertThat(archived.revision()).isEqualTo(2);
        assertThat(archived.archive(2, NOW.plusSeconds(2))).isSameAs(archived);
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> archived.edit(content, 2, NOW.plusSeconds(2)))
                .extracting(DomainException::code).isEqualTo(DomainException.Code.TEST_CASE_ARCHIVED);
    }
}
