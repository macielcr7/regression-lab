package dev.regressionlab.testmanagement.infra.api;

import dev.regressionlab.testmanagement.infra.telemetry.ImportTracing;
import io.micrometer.core.instrument.MeterRegistry;
import io.opentelemetry.api.trace.SpanKind;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
class RequestLogFilter extends OncePerRequestFilter {
    private static final Logger LOG = LoggerFactory.getLogger(RequestLogFilter.class);

    private final ImportTracing tracing;
    private final MeterRegistry metrics;

    RequestLogFilter(ImportTracing tracing, MeterRegistry metrics) {
        this.tracing = tracing;
        this.metrics = metrics;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(request.getContextPath() + "/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = UUID.randomUUID().toString();
        response.setHeader("X-Request-Id", requestId);
        MDC.put("requestId", requestId);
        long start = System.nanoTime();
        try (var trace = tracing.start("api.request", SpanKind.SERVER, null)) {
            trace.span().setAttribute("request.id", requestId);
            try {
                chain.doFilter(request, response);
            } finally {
                Object match = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
                String route = match == null ? "unmatched" : match.toString();
                trace.span().updateName(request.getMethod() + " " + route)
                        .setAttribute("http.response.status_code", response.getStatus());
                if (response.getStatus() == 202 && route.endsWith("/imports")) {
                    metrics.timer("regressionlab.imports.accept").record(System.nanoTime() - start, TimeUnit.NANOSECONDS);
                }
                LOG.info("requestId={} method={} route={} status={}", requestId, request.getMethod(), route, response.getStatus());
            }
        } finally {
            MDC.remove("requestId");
        }
    }
}
