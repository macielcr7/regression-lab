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

    @Test
    void automationReferenceTrimsEdgesAndValidatesReceivedCodePoints() {
        AutomationReference reference = new AutomationReference("  CheckoutTest  ", "\u2003appliesValidCoupon\u2003");
        assertThat(reference.className()).isEqualTo("CheckoutTest");
        assertThat(reference.testName()).isEqualTo("appliesValidCoupon");

        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> new AutomationReference("CheckoutTest", " "))
                .extracting(DomainException::field).isEqualTo("automationRef.testName");
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> new AutomationReference("Checkout\tTest", "test"))
                .extracting(DomainException::field).isEqualTo("automationRef.className");
        assertThatExceptionOfType(DomainException.class)
                .isThrownBy(() -> new AutomationReference("x".repeat(257), "test"))
                .extracting(DomainException::field).isEqualTo("automationRef.className");
    }

    @Test
    void automationReferenceChangesArePartOfTheCaseRevision() {
        TestCase created = TestCase.create(TestCaseContent.fromInput("Case", List.of("Step"), "Okay",
                new AutomationReference(" CheckoutTest ", "appliesValidCoupon")), NOW);
        TestCase updated = created.edit(created.content().withAutomationRef(
                new AutomationReference("CheckoutTest", "rejectsExpiredCoupon")), created.revision(), NOW.plusSeconds(1));

        assertThat(updated.revision()).isEqualTo(created.revision() + 1);
        assertThat(updated.content().automationRef().testName()).isEqualTo("rejectsExpiredCoupon");
    }
}
