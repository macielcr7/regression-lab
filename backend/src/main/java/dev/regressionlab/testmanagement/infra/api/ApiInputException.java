package dev.regressionlab.testmanagement.infra.api;

final class ApiInputException extends RuntimeException {
    private final int status;
    private final String code;

    ApiInputException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    int status() {
        return status;
    }

    String code() {
        return code;
    }
}
