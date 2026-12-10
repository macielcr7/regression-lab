package dev.regressionlab.testmanagement.domain;

public final class DomainException extends RuntimeException {
    public enum Code {
        VALIDATION_ERROR, TEST_CASE_ARCHIVED, TEST_RUN_CLOSED, TEST_RUN_PENDING_ITEMS,
        TEST_RUN_ITEM_NOT_FOUND, RESULT_NOTE_REQUIRED, REVISION_CONFLICT
    }

    private final Code code;
    private final String field;

    public DomainException(Code code, String message) {
        this(code, null, message);
    }

    public DomainException(Code code, String field, String message) {
        super(message);
        this.code = code;
        this.field = field;
    }

    public static DomainException invalid(String field, String message) {
        return new DomainException(Code.VALIDATION_ERROR, field, message);
    }

    public static DomainException revisionConflict() {
        return new DomainException(Code.REVISION_CONFLICT, "The resource revision changed.");
    }

    public Code code() {
        return code;
    }

    public String field() {
        return field;
    }
}
