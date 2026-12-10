package dev.regressionlab.testmanagement.application.query;

import java.util.List;

public record PageResult<T>(List<T> items, PageRequest request, long totalElements) {
    public PageResult {
        items = List.copyOf(items);
    }

    public long totalPages() {
        return Math.ceilDiv(totalElements, request.size());
    }
}
