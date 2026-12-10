package dev.regressionlab.testmanagement.domain.entity.testrun;

import java.util.List;

public record TestRunSummary(int total, int pending, int passed, int failed, int blocked) {
    public static TestRunSummary from(List<TestRunItem> items) {
        int pending = 0;
        int passed = 0;
        int failed = 0;
        int blocked = 0;
        for (TestRunItem item : items) {
            switch (item.status()) {
                case PENDING -> pending++;
                case PASSED -> passed++;
                case FAILED -> failed++;
                case BLOCKED -> blocked++;
            }
        }
        return new TestRunSummary(items.size(), pending, passed, failed, blocked);
    }
}
