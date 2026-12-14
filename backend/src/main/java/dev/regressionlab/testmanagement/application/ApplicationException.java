package dev.regressionlab.testmanagement.application;

import java.util.List;
import java.util.UUID;

public final class ApplicationException extends RuntimeException {
    public enum Code {
        TEST_CASE_NOT_FOUND, TEST_RUN_NOT_FOUND, TEST_RUN_IMPORT_NOT_FOUND, TEST_CASE_UNAVAILABLE,
        IDEMPOTENCY_KEY_REUSED, WRITE_RETRYABLE, GATE_BASELINE_OPEN, GATE_BASELINE_REQUIRED, GATE_BASELINE_UNAVAILABLE
    }

    private final Code code;
    private final List<UUID> unavailableCaseIds;

    private ApplicationException(Code code, String message, List<UUID> unavailableCaseIds) {
        super(message);
        this.code = code;
        this.unavailableCaseIds = List.copyOf(unavailableCaseIds);
    }

    public static ApplicationException caseNotFound() {
        return new ApplicationException(Code.TEST_CASE_NOT_FOUND, "The test case was not found.", List.of());
    }

    public static ApplicationException runNotFound() {
        return new ApplicationException(Code.TEST_RUN_NOT_FOUND, "The test run was not found.", List.of());
    }

    public static ApplicationException importNotFound() {
        return new ApplicationException(Code.TEST_RUN_IMPORT_NOT_FOUND, "The test run import was not found.", List.of());
    }

    public static ApplicationException unavailableCases(List<UUID> ids) {
        return new ApplicationException(Code.TEST_CASE_UNAVAILABLE, "One or more selected test cases are unavailable.", ids);
    }

    public static ApplicationException idempotencyKeyReused() {
        return new ApplicationException(Code.IDEMPOTENCY_KEY_REUSED, "The key was used with different request data.", List.of());
    }

    public static ApplicationException writeRetryable() {
        return new ApplicationException(Code.WRITE_RETRYABLE, "Retry with the original key.", List.of());
    }

    public static ApplicationException baseline(Code code) {
        return new ApplicationException(code, "Choose a closed reference run.", List.of());
    }

    public Code code() {
        return code;
    }

    public List<UUID> unavailableCaseIds() {
        return unavailableCaseIds;
    }
}
