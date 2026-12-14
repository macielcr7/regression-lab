package dev.regressionlab.testmanagement.infra.api;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.domain.DomainException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

@RestControllerAdvice
class ApiExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(DomainException.class)
    ResponseEntity<ProblemDetail> domain(DomainException exception) {
        int status = switch (exception.code()) {
            case VALIDATION_ERROR -> 400;
            case TEST_RUN_ITEM_NOT_FOUND -> 404;
            case TEST_CASE_ARCHIVED, TEST_RUN_CLOSED, TEST_RUN_PENDING_ITEMS -> 409;
            case RESULT_NOTE_REQUIRED -> 422;
            case REVISION_CONFLICT -> 412;
        };
        ProblemDetail problem = problem(status, exception.code().name(), exception.getMessage());
        if (exception.field() != null) {
            problem.setProperty("fieldErrors", List.of(new FieldError(exception.field(), exception.getMessage())));
        }
        return response(problem);
    }

    @ExceptionHandler(ApplicationException.class)
    ResponseEntity<ProblemDetail> application(ApplicationException exception) {
        int status = switch (exception.code()) {
            case TEST_CASE_NOT_FOUND, TEST_RUN_NOT_FOUND, TEST_RUN_IMPORT_NOT_FOUND -> 404;
            case TEST_CASE_UNAVAILABLE, GATE_BASELINE_OPEN, GATE_BASELINE_REQUIRED -> 422;
            case IDEMPOTENCY_KEY_REUSED, GATE_BASELINE_UNAVAILABLE -> 409;
            case WRITE_RETRYABLE -> 503;
        };
        ProblemDetail problem = problem(status, exception.code().name(), exception.getMessage());
        if (!exception.unavailableCaseIds().isEmpty()) {
            problem.setProperty("unavailableCaseIds", exception.unavailableCaseIds());
        }
        if (status == 503) {
            return ResponseEntity.status(status).header(HttpHeaders.RETRY_AFTER, "1")
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
        }
        return response(problem);
    }

    @ExceptionHandler(ApiInputException.class)
    ResponseEntity<ProblemDetail> input(ApiInputException exception) {
        return response(problem(exception.status(), exception.code(), exception.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> malformed() {
        String message = "Provide a JSON body with the expected fields and types.";
        ProblemDetail problem = problem(400, "VALIDATION_ERROR", message);
        problem.setProperty("fieldErrors", List.of(new FieldError("body", message)));
        return response(problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> invalidFields(MethodArgumentNotValidException exception) {
        ProblemDetail problem = problem(400, "VALIDATION_ERROR", "Provide the required fields.");
        problem.setProperty("fieldErrors", exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldError(error.getField(), error.getDefaultMessage())).toList());
        return response(problem);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ProblemDetail> unsupportedMediaType() {
        return response(problem(415, "UNSUPPORTED_MEDIA_TYPE", "Send the supported content type for this operation."));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<ProblemDetail> importPayloadTooLarge() {
        return response(problem(413, "IMPORT_PAYLOAD_TOO_LARGE", "The upload exceeds the allowed size."));
    }

    @ExceptionHandler(MultipartException.class)
    ResponseEntity<ProblemDetail> malformedUpload() {
        String message = "Provide one JUnit XML file in a multipart request.";
        ProblemDetail problem = problem(400, "VALIDATION_ERROR", message);
        problem.setProperty("fieldErrors", List.of(new FieldError("file", message)));
        return response(problem);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> unexpected(Exception exception) {
        if (exception instanceof ErrorResponse error && error.getStatusCode().is4xxClientError()) {
            ProblemDetail problem = problem(error.getStatusCode().value(), "VALIDATION_ERROR",
                    "The request cannot be processed at this endpoint.");
            return ResponseEntity.status(problem.getStatus()).headers(error.getHeaders())
                    .contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
        }
        LOG.error("Unexpected API error of type {}", exception.getClass().getName());
        return response(problem(500, "INTERNAL_ERROR", "An unexpected error occurred."));
    }

    private static ProblemDetail problem(int status, String code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(status), detail);
        problem.setProperty("code", code);
        return problem;
    }

    private static ResponseEntity<ProblemDetail> response(ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus()).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }

    record FieldError(String field, String message) {
    }
}
