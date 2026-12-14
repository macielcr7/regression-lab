package dev.regressionlab.testmanagement.infra.telemetry;

import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.trace.*;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import io.opentelemetry.context.propagation.TextMapGetter;
import io.opentelemetry.exporter.otlp.http.trace.OtlpHttpSpanExporter;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import io.opentelemetry.sdk.trace.samplers.Sampler;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public final class ImportTracing implements AutoCloseable {
    private static final TextMapGetter<String> HEADER = new TextMapGetter<>() {
        public Iterable<String> keys(String carrier) { return List.of("traceparent"); }
        public String get(String carrier, String key) { return "traceparent".equals(key) ? carrier : null; }
    };

    private final SdkTracerProvider provider;
    private final Tracer tracer;

    public ImportTracing(@Value("${regression-lab.tracing.endpoint:}") String endpoint,
                         @Value("${regression-lab.tracing.probability:0.1}") double probability,
                         @Value("${spring.profiles.active:api}") String service) {
        var builder = SdkTracerProvider.builder()
                .setResource(Resource.create(Attributes.builder().put("service.name", "regression-lab-" + service).build()))
                .setSampler(Sampler.parentBased(Sampler.traceIdRatioBased(endpoint.isBlank() ? 0 : probability)));
        if (!endpoint.isBlank()) {
            var exporter = OtlpHttpSpanExporter.builder().setEndpoint(endpoint)
                    .setTimeout(Duration.ofSeconds(2)).build();
            builder.addSpanProcessor(BatchSpanProcessor.builder(exporter)
                    .setMaxQueueSize(1024).setMaxExportBatchSize(128).build());
        }
        provider = builder.build();
        tracer = provider.get("regression-lab");
    }

    public Trace start(String operation, SpanKind kind, String parent) {
        Context origin = parent == null ? Context.root()
                : W3CTraceContextPropagator.getInstance().extract(Context.root(), parent, HEADER);
        Span span = tracer.spanBuilder(operation).setSpanKind(kind).setParent(origin).startSpan();
        // Without a processor the SDK may return a non-recording, invalid span.
        if (!span.getSpanContext().isValid()) {
            var previous = Span.fromContext(origin).getSpanContext();
            var ids = io.opentelemetry.sdk.trace.IdGenerator.random();
            span = Span.wrap(SpanContext.create(previous.isValid() ? previous.getTraceId() : ids.generateTraceId(),
                    ids.generateSpanId(), TraceFlags.getDefault(), TraceState.getDefault()));
        }
        MDC.put("traceId", span.getSpanContext().getTraceId());
        MDC.put("spanId", span.getSpanContext().getSpanId());
        return new Trace(span, span.makeCurrent());
    }

    public static String parent() {
        var context = Span.current().getSpanContext();
        if (!context.isValid()) return null;
        return "00-" + context.getTraceId() + "-" + context.getSpanId() + "-" + context.getTraceFlags().asHex();
    }

    public static void correlate(UUID importId, UUID eventId) {
        Span.current().setAttribute("import.id", importId.toString());
        if (eventId != null) Span.current().setAttribute("event.id", eventId.toString());
    }

    public record Trace(Span span, Scope scope) implements AutoCloseable {
        @Override
        public void close() {
            scope.close();
            span.end();
            MDC.remove("traceId");
            MDC.remove("spanId");
        }
    }

    @Override
    public void close() {
        provider.close();
    }
}
