package dev.regressionlab.testmanagement.infra.api;

import dev.regressionlab.testmanagement.application.query.PageResult;
import java.util.List;
import java.util.function.Function;

public record PageResponse<T>(List<T> items, int page, int size, long totalElements, long totalPages) {
    public static <T, R> PageResponse<R> from(PageResult<T> result, Function<T, R> mapper) {
        return new PageResponse<>(result.items().stream().map(mapper).toList(),
                result.request().page(), result.request().size(), result.totalElements(), result.totalPages());
    }
}
