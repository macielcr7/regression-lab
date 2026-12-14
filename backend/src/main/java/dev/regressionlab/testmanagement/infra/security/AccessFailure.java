package dev.regressionlab.testmanagement.infra.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.web.csrf.CsrfException;

final class AccessFailure {
    private AccessFailure() {}

    static void write(HttpServletResponse response, int status, Exception error) throws IOException {
        if (error instanceof AuthenticationServiceException) status = 503;
        String code = switch (status) {
            case 401 -> "AUTHENTICATION_REQUIRED";
            case 403 -> error instanceof CsrfException ? "CSRF_INVALID" : "ACCESS_DENIED";
            default -> "IDENTITY_UNAVAILABLE";
        };
        LoggerFactory.getLogger(AccessFailure.class).info("Access refused code={}", code);
        response.setStatus(status);
        response.setContentType("application/problem+json");
        response.setHeader("Cache-Control", "no-store");
        if (status == 401) response.setHeader("WWW-Authenticate", "Bearer");
        if (status == 503) response.setHeader("Retry-After", "5");
        response.getWriter().write("""
                {"type":"about:blank","title":"%s","detail":"%s","status":%d,"code":"%s"}
                """.formatted(HttpStatus.valueOf(status).getReasonPhrase(), code, status, code));
    }
}
