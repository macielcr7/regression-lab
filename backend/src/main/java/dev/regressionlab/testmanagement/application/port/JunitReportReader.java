package dev.regressionlab.testmanagement.application.port;

import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportError;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.JunitTestResult;
import java.util.List;

public interface JunitReportReader {
    List<JunitTestResult> read(byte[] xml);

    final class InvalidReport extends RuntimeException {
        private final ImportError.Code code;

        public InvalidReport(ImportError.Code code) {
            super(code.name());
            this.code = code;
        }

        public ImportError.Code code() {
            return code;
        }
    }
}
