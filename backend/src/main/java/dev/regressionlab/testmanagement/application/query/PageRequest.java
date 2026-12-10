package dev.regressionlab.testmanagement.application.query;

import dev.regressionlab.testmanagement.domain.DomainException;

public record PageRequest(int page, int size) {
    public PageRequest {
        if (page < 0 || page > 100_000) {
            throw DomainException.invalid("page", "Choose a page between 0 and 100000.");
        }
        if (size < 1 || size > 50) {
            throw DomainException.invalid("size", "Choose a page size between 1 and 50.");
        }
    }

    public int offset() {
        return page * size;
    }
}
