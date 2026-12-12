package dev.regressionlab.testmanagement.application.port;

import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportEvent;

public interface ImportOutbox {
    void append(ImportEvent event);
}
