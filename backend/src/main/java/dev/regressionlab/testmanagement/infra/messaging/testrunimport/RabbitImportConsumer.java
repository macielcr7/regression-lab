package dev.regressionlab.testmanagement.infra.messaging.testrunimport;

import com.rabbitmq.client.Channel;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.ProcessTestRunImportUseCase;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportEvent;
import dev.regressionlab.testmanagement.infra.telemetry.ImportTracing;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.opentelemetry.api.trace.SpanKind;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.listener.api.ChannelAwareMessageListener;

public final class RabbitImportConsumer implements ChannelAwareMessageListener {
    public static final String PROCESS_QUEUE = "test-run-imports.process";
    public static final String FAILED_QUEUE = "test-run-imports.dlq";
    private static final Logger LOG = LoggerFactory.getLogger(RabbitImportConsumer.class);
    private final ProcessTestRunImportUseCase process;
    private final ImportEnvelopeCodec codec;
    private final Duration recoveryDelay;
    private final ImportTracing tracing;
    private final Timer waiting;
    private final Timer processing;
    private final Counter invalidEnvelopes;
    private final Counter recoveredDeliveries;

    public RabbitImportConsumer(ProcessTestRunImportUseCase process, ImportEnvelopeCodec codec, Duration recoveryDelay,
                                MeterRegistry metrics, ImportTracing tracing) {
        this.tracing = tracing;
        this.process = process;
        this.codec = codec;
        this.recoveryDelay = recoveryDelay;
        this.waiting = metrics.timer("regressionlab.imports.waiting");
        this.processing = metrics.timer("regressionlab.imports.processing");
        this.invalidEnvelopes = metrics.counter("regressionlab.imports.invalid.envelopes");
        this.recoveredDeliveries = metrics.counter("regressionlab.imports.delivery.recovery");
    }

    @Override
    public void onMessage(Message message, Channel channel) throws IOException, InterruptedException {
        long deliveryTag = message.getMessageProperties().getDeliveryTag();
        ImportEvent event = codec.decodeProcess(message).orElse(null);
        if (event == null) {
            invalidEnvelopes.increment();
            LOG.warn("Import message rejected code=INVALID_ENVELOPE");
            channel.basicReject(deliveryTag, false);
            return;
        }

        var headers = message.getMessageProperties().getHeaders();
        if (headers.get("x-sent-at") instanceof Long sent && sent > 0 && sent <= System.currentTimeMillis()) {
            waiting.record(Duration.between(Instant.ofEpochMilli(sent), Instant.now()));
        }
        String parent = headers.get("traceparent") instanceof String value && value.length() == 55 ? value : null;
        try (var trace = tracing.start("imports.consume", SpanKind.CONSUMER, parent)) {
            ImportTracing.correlate(event.importId(), event.id());
            trace.span().setAttribute("processing.attempt", event.processingAttempt())
                    .setAttribute("redelivered", Boolean.TRUE.equals(message.getMessageProperties().isRedelivered()));
            consume(channel, deliveryTag, event);
        }
    }

    private void consume(Channel channel, long deliveryTag, ImportEvent event) throws IOException, InterruptedException {
        long started = System.nanoTime();
        try {
            process.execute(event);
        } catch (RuntimeException error) {
            recoveredDeliveries.increment();
            LOG.warn("Import delivery awaiting recovery errorType={} importId={} eventId={} processingAttempt={}",
                    error.getClass().getSimpleName(), event.importId(), event.id(), event.processingAttempt());
            // Keep the delivery unacknowledged and retain its prefetch slot until the recovery delay expires.
            Thread.sleep(recoveryDelay);
            channel.basicNack(deliveryTag, false, true);
            return;
        }
        long elapsed = System.nanoTime() - started;
        processing.record(elapsed, TimeUnit.NANOSECONDS);
        channel.basicAck(deliveryTag, false);
        LOG.info("Import delivery acknowledged importId={} eventId={} processingAttempt={} durationMs={}",
                event.importId(), event.id(), event.processingAttempt(), TimeUnit.NANOSECONDS.toMillis(elapsed));
    }
}
