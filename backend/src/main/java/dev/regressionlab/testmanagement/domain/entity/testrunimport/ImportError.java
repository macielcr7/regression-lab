package dev.regressionlab.testmanagement.domain.entity.testrunimport;

public record ImportError(Code code, String detail) {
    public enum Code {
        JUNIT_XML_INVALID("The uploaded file could not be read as valid JUnit XML."),
        JUNIT_REPORT_UNSUPPORTED("Use a JUnit report with a testsuite or testsuites root and at least one test."),
        JUNIT_REPORT_LIMIT("The report exceeds the supported nesting or test count."),
        TEST_RUN_CLOSED("The run was closed before the import could be applied."),
        IMPORT_PROCESSING_FAILED("The processing attempts were exhausted.");

        private final String detail;

        Code(String detail) {
            this.detail = detail;
        }

        public ImportError problem() {
            return new ImportError(this, detail);
        }
    }
}
