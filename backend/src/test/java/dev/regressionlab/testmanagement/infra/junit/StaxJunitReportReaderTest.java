package dev.regressionlab.testmanagement.infra.junit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.regressionlab.testmanagement.application.port.JunitReportReader;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportError;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.JunitTestResult;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class StaxJunitReportReaderTest {
    private final StaxJunitReportReader reader = new StaxJunitReportReader();

    @Test
    void readsNestedSuitesAndMapsTheFixtureInDocumentOrder() throws Exception {
        var file = Path.of("..", "specs", "v0.3", "examples", "junit-checkout.xml");
        var results = reader.read(Files.readAllBytes(file));
        assertThat(results).extracting(JunitTestResult::position).containsExactly(1, 2, 3, 4);
        assertThat(results).extracting(JunitTestResult::status).containsExactly(JunitTestResult.Status.PASSED,
                JunitTestResult.Status.FAILED, JunitTestResult.Status.PASSED, JunitTestResult.Status.SKIPPED);
        assertThat(results.get(1).failureNote()).isEqualTo("A mensagem de cupom vencido não apareceu.");
    }

    @Test
    void parsesSingleSuiteErrorsAndKeepsOnlyValidIdentityParts() {
        var reports = reader.read(bytes("""
                <testsuite>
                  <testcase classname="CheckoutTest" name=" failsWithError  "><error/></testcase>
                  <testcase name="missingClass" />
                  <testcase classname="CheckoutTest" name="ignored"><failure/><skipped/></testcase>
                </testsuite>
                """));
        assertThat(reports.getFirst().testName()).isEqualTo("failsWithError");
        assertThat(reports.getFirst().failureNote()).isEqualTo("Failure reported by JUnit.");
        assertThat(reports.get(1).className()).isNull();
        assertThat(reports.get(1).testName()).isEqualTo("missingClass");
        assertThat(reports.get(2).status()).isEqualTo(JunitTestResult.Status.SKIPPED);
    }

    @Test
    void rejectsMalformedDocumentsDtdAndUnsupportedRoots() {
        rejects("<testsuite><testcase></testsuite>", ImportError.Code.JUNIT_XML_INVALID);
        rejects("<!DOCTYPE testsuite><testsuite><testcase/></testsuite>", ImportError.Code.JUNIT_XML_INVALID);
        rejects("<report/>", ImportError.Code.JUNIT_REPORT_UNSUPPORTED);
        rejects("<testsuite/>", ImportError.Code.JUNIT_REPORT_UNSUPPORTED);
    }

    @Test
    void enforcesDepthAndTestCountWithBoundedNotes() {
        String repeated = "<testcase classname=\"c\" name=\"t\"/>";
        assertThat(reader.read(bytes("<testsuite>" + repeated.repeat(2000) + "</testsuite>"))).hasSize(2000);
        rejects("<testsuite>" + repeated.repeat(2001) + "</testsuite>", ImportError.Code.JUNIT_REPORT_LIMIT);
        rejects("<testsuite>" + "<element>".repeat(64) + "</element>".repeat(64) + "</testsuite>",
                ImportError.Code.JUNIT_REPORT_LIMIT);
        var results = reader.read(bytes("<testsuite><testcase><failure message=\"" + "🧪".repeat(1001)
                + "\"/></testcase></testsuite>"));
        assertThat(results.getFirst().failureNote()).isEqualTo("🧪".repeat(1000));
    }

    private void rejects(String document, ImportError.Code code) {
        assertThatThrownBy(() -> reader.read(bytes(document))).isInstanceOfSatisfying(JunitReportReader.InvalidReport.class,
                invalid -> assertThat(invalid.code()).isEqualTo(code));
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
