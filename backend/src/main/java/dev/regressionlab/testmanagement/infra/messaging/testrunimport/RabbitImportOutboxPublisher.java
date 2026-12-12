package dev.regressionlab.testmanagement.infra.messaging.testrunimport;

import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportEvent;
import dev.regressionlab.testmanagement.infra.repository.testrunimport.jdbc.JdbcImportOutbox;
import dev.regressionlab.testmanagement.infra.repository.testrunimport.jdbc.JdbcImportOutbox.Lease;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.dao.DataAccessException;
import org.springframework.scheduling.annotation.Scheduled;

public final class RabbitImportOutboxPublisher {
    private static final Logger LOG = LoggerFactory.getLogger(RabbitImportOutboxPublisher.class);
    private static final int MAX_PER_POLL = 20;
    public static final String PROCESS_EXCHANGE = "test-run-imports";
    public static final String PROCESS_ROUTE = "process";
    public static final String FAILED_EXCHANGE = "test-run-imports.dead";
    public static final String FAILED_ROUTE = "failed";
    private final JdbcImportOutbox outbox;
    private final RabbitTemplate rabbit;
    private final ImportEnvelopeCodec codec;

    public RabbitImportOutboxPublisher(JdbcImportOutbox outbox, RabbitTemplate rabbit, ImportEnvelopeCodec codec) {
        this.outbox = outbox;
        this.rabbit = rabbit;
        this.codec = codec;
    }

    @Scheduled(fixedDelayString = "${regression-lab.import-messaging.poll-delay}")
    public void publishDue() {
        try {
            for (int i = 0; i < MAX_PER_POLL; i++) {
                // Lease one event at a time so waiting for a prior confirm never consumes its lease.
                Lease lease = outbox.claim().orElse(null);
                if (lease == null || !publish(lease)) {
                    return;
                }
            }
        } catch (DataAccessException error) {
            LOG.warn("Import outbox database failure errorType={}", error.getClass().getSimpleName());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        }
    }

    private boolean publish(Lease lease) throws InterruptedException {
        ImportEvent event = lease.event();
        // The event ID is stable. A fresh correlation ID isolates late returns from older sends.
        CorrelationData correlation = new CorrelationData(lease.token().toString());
        String failure = send(event, lease.schemaVersion(), correlation);
        if (failure == null) {
            boolean saved = outbox.markPublished(lease);
            LOG.info("Import event publish result={} importId={} eventId={} processingAttempt={} type={} publishAttempts={}",
                    saved ? "PUBLISHED" : "LEASE_EXPIRED", event.importId(), event.id(), event.processingAttempt(),
                    event.type(), lease.publishAttempts());
            return true;
        }
        boolean saved = outbox.reschedule(lease);
        LOG.warn("Import event publish interrupted code={} rescheduled={} importId={} eventId={} processingAttempt={} type={} publishAttempts={}",
                failure, saved, event.importId(), event.id(), event.processingAttempt(), event.type(), lease.publishAttempts());
        return "UNROUTABLE".equals(failure);
    }

    private String send(ImportEvent event, int schemaVersion, CorrelationData correlation) throws InterruptedException {
        boolean failed = event.type() == ImportEvent.Type.FAILED;
        try {
            rabbit.send(failed ? FAILED_EXCHANGE : PROCESS_EXCHANGE, failed ? FAILED_ROUTE : PROCESS_ROUTE,
                    codec.encode(event, schemaVersion), correlation);
            var confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);
            if (correlation.getReturned() != null) {
                return "UNROUTABLE";
            }
            return confirm.ack() ? null : "BROKER_NACK";
        } catch (TimeoutException error) {
            return "CONFIRM_TIMEOUT";
        } catch (ExecutionException error) {
            return "CONFIRM_FAILURE";
        } catch (AmqpException error) {
            return "BROKER_UNAVAILABLE";
        }
    }
}
