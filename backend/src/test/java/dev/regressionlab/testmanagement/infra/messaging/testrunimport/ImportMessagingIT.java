package dev.regressionlab.testmanagement.infra.messaging.testrunimport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

import dev.regressionlab.testmanagement.application.usecase.testrunimport.ProcessTestRunImportUseCase;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportError;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportEvent;
import dev.regressionlab.testmanagement.infra.repository.testrunimport.jdbc.JdbcImportOutbox;
import dev.regressionlab.testmanagement.infra.telemetry.ImportTracing;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(properties = "regression-lab.import-messaging.poll-delay=1h")
@ActiveProfiles("api")
@Testcontainers
class ImportMessagingIT {
    @org.springframework.beans.factory.annotation.Autowired ImportTracing tracing;
    @Container
    private static final PostgreSQLContainer DATABASE = new PostgreSQLContainer("postgres:18.7-alpine");

    @Container
    private static final RabbitMQContainer BROKER = new RabbitMQContainer("rabbitmq:4.3.8-management-alpine");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
        registry.add("spring.rabbitmq.host", BROKER::getHost);
        registry.add("spring.rabbitmq.port", BROKER::getAmqpPort);
        registry.add("spring.rabbitmq.username", BROKER::getAdminUsername);
        registry.add("spring.rabbitmq.password", BROKER::getAdminPassword);
    }

    @Autowired private JdbcTemplate jdbc;
    @Autowired private JdbcImportOutbox outbox;
    @Autowired private RabbitImportOutboxPublisher publisher;
    @Autowired private RabbitTemplate rabbit;
    @Autowired private AmqpAdmin admin;
    @Autowired private ConnectionFactory connection;
    @Autowired private ImportEnvelopeCodec codec;
    @Autowired private ObjectMapper json;
    @Autowired private ProcessTestRunImportUseCase actualProcess;

    @BeforeEach
    void reset() {
        jdbc.execute("truncate outbox_events, test_run_import_entries, test_run_imports, test_run_attempts, test_run_items, test_runs");
        admin.purgeQueue(RabbitImportConsumer.PROCESS_QUEUE);
        admin.purgeQueue(RabbitImportConsumer.FAILED_QUEUE);
    }

    @Test
    void returnedPublishAndExpiredLeaseKeepTheSameEventPublishable() {
        ImportEvent original = ImportEvent.process(UUID.randomUUID(), 1, availableOnDatabase());
        insertQueuedImport(original);
        outbox.append(original);

        var binding = new Binding(RabbitImportConsumer.PROCESS_QUEUE, Binding.DestinationType.QUEUE,
                RabbitImportOutboxPublisher.PROCESS_EXCHANGE, RabbitImportOutboxPublisher.PROCESS_ROUTE, null);
        admin.removeBinding(binding);
        try {
            publisher.publishDue();
            assertThat(jdbc.queryForObject("""
                    select published_at is null and publish_attempts = 1 and next_publish_at > clock_timestamp()
                    from outbox_events where event_id = ?
                    """, Boolean.class, original.id())).isTrue();
            assertThat(outbox.claim()).isEmpty();
        } finally {
            admin.declareBinding(binding);
        }

        jdbc.update("update outbox_events set next_publish_at = null where event_id = ?", original.id());
        var expired = outbox.claim().orElseThrow();
        assertThat(outbox.claim()).isEmpty();
        jdbc.update("update outbox_events set lease_until = clock_timestamp() where event_id = ?", original.id());
        assertThat(outbox.markPublished(expired)).isFalse();
        var replacement = outbox.claim().orElseThrow();
        assertThat(replacement.event()).isEqualTo(original);
        assertThat(replacement.token()).isNotEqualTo(expired.token());
        assertThat(outbox.reschedule(expired)).isFalse();

        jdbc.update("update outbox_events set lease_until = clock_timestamp() where event_id = ?", original.id());
        publisher.publishDue();
        Message delivered = rabbit.receive(RabbitImportConsumer.PROCESS_QUEUE, 5_000);
        assertThat(delivered).isNotNull();
        assertThat(codec.decodeProcess(delivered)).contains(original);
        assertThat(delivered.getMessageProperties().getReceivedDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(jdbc.queryForObject("""
                select published_at is not null and publish_attempts = 4 and lease_token is null
                from outbox_events where event_id = ?
                """, Boolean.class, original.id())).isTrue();
    }

    @Test
    void rejectsMalformedEnvelopeToDeadLettersAndRetainsAFailedDeliveryForRetry() {
        var process = mock(ProcessTestRunImportUseCase.class);
        doThrow(new IllegalStateException("Synthetic unavailable storage")).doNothing().when(process).execute(any());
        var listener = startListener(process);
        try {
            ImportEvent original = ImportEvent.process(UUID.randomUUID(), 1, Instant.now().truncatedTo(ChronoUnit.SECONDS));
            Message malformed = codec.encode(original, 99);
            rabbit.send("", RabbitImportConsumer.PROCESS_QUEUE, malformed);
            Message deadLetter = rabbit.receive(RabbitImportConsumer.FAILED_QUEUE, 5_000);
            assertThat(deadLetter).isNotNull();
            assertThat(deadLetter.getBody()).isEqualTo(malformed.getBody());
            assertThat(deadLetter.getMessageProperties().getHeaders()).containsKey("x-death");

            rabbit.send(RabbitImportOutboxPublisher.PROCESS_EXCHANGE, RabbitImportOutboxPublisher.PROCESS_ROUTE,
                    codec.encode(original, 1));
            verify(process, timeout(5_000).times(2)).execute(original);
        } finally {
            listener.stop();
        }
        assertThat(rabbit.receive(RabbitImportConsumer.PROCESS_QUEUE, 250)).isNull();
    }

    @Test
    void redeliversAfterAnAttemptCommitsBeforeAck() {
        var original = ImportEvent.process(UUID.randomUUID(), 1, availableOnDatabase());
        UUID runId = insertQueuedImport(original);
        UUID caseId = UUID.randomUUID();
        UUID itemId = UUID.randomUUID();
        jdbc.update("""
                insert into test_cases (id, title, steps, expected_result, status, created_at, updated_at)
                values (?, 'Checkout', '["Run checkout"]', 'Coupon applied', 'ACTIVE', current_timestamp, current_timestamp)
                """, caseId);
        jdbc.update("""
                insert into test_run_items (id, run_id, case_id, position, title, steps, expected_result, status,
                                            automation_class_name, automation_test_name)
                values (?, ?, ?, 1, 'Checkout', '["Run checkout"]', 'Coupon applied', 'PENDING', 'CheckoutTest', 'apply')
                """, itemId, runId, caseId);
        jdbc.update("""
                update test_run_imports set report_xml = convert_to(?, 'UTF8'), expected_revisions = jsonb_build_object(?::text, 0)
                where id = ?
                """, "<testsuite><testcase classname=\"CheckoutTest\" name=\"apply\"/></testsuite>",
                itemId.toString(), original.importId());

        var received = new AtomicInteger();
        var worker = mock(ProcessTestRunImportUseCase.class);
        doAnswer(invocation -> {
            actualProcess.execute(invocation.getArgument(0));
            if (received.getAndIncrement() == 0) {
                throw new IllegalStateException("Delivery interrupted after commit");
            }
            return null;
        }).when(worker).execute(any());
        var listener = startListener(worker);
        try {
            outbox.append(original);
            publisher.publishDue();
            verify(worker, timeout(5_000).times(2)).execute(original);
        } finally {
            listener.stop();
        }
        assertThat(received.get()).isEqualTo(2);
        assertThat(jdbc.queryForObject("select status from test_run_imports where id = ?", String.class, original.importId()))
                .isEqualTo("COMPLETED");
        assertThat(jdbc.queryForObject("select count(*) from test_run_attempts where import_id = ?", Long.class,
                original.importId())).isEqualTo(1L);
        assertThat(rabbit.receive(RabbitImportConsumer.PROCESS_QUEUE, 250)).isNull();
    }

    @Test
    void publishesTerminalEventToDeadLettersWithOnlyVersionedMetadata() {
        ImportEvent initial = ImportEvent.process(UUID.randomUUID(), 1, availableOnDatabase());
        insertQueuedImport(initial);
        jdbc.update("""
                update test_run_imports set status = 'FAILED', processing_attempts = 4, report_xml = null,
                    error_code = 'IMPORT_PROCESSING_FAILED', finished_at = current_timestamp
                where id = ?
                """, initial.importId());
        ImportEvent failure = ImportEvent.failed(initial.importId(), 4, initial.availableAt(),
                ImportError.Code.IMPORT_PROCESSING_FAILED);
        outbox.append(failure);

        var binding = new Binding(RabbitImportConsumer.FAILED_QUEUE, Binding.DestinationType.QUEUE,
                RabbitImportOutboxPublisher.FAILED_EXCHANGE, RabbitImportOutboxPublisher.FAILED_ROUTE, null);
        admin.removeBinding(binding);
        try {
            publisher.publishDue();
            assertThat(jdbc.queryForObject("""
                    select published_at is null and publish_attempts = 1 and next_publish_at is not null
                    from outbox_events where event_id = ?
                    """, Boolean.class, failure.id())).isTrue();
        } finally {
            admin.declareBinding(binding);
        }

        jdbc.update("update outbox_events set next_publish_at = null where event_id = ?", failure.id());
        publisher.publishDue();

        Message deadLetter = rabbit.receive(RabbitImportConsumer.FAILED_QUEUE, 5_000);
        assertThat(deadLetter).isNotNull();
        assertThat(deadLetter.getMessageProperties().getReceivedDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(json.readTree(deadLetter.getBody())).isEqualTo(json.readTree("""
                {"eventId":"%s","importId":"%s","schemaVersion":1,"type":"FAILED",
                    "processingAttempt":4,"failureCode":"IMPORT_PROCESSING_FAILED"}
                """.formatted(failure.id(), failure.importId())));
        assertThat(jdbc.queryForObject("""
                select published_at is not null and publish_attempts = 2 from outbox_events where event_id = ?
                """, Boolean.class, failure.id())).isTrue();
    }

    private SimpleMessageListenerContainer startListener(ProcessTestRunImportUseCase processor) {
        var consumer = new RabbitImportConsumer(processor, codec, Duration.ofMillis(25), new SimpleMeterRegistry(), tracing);
        var listener = new SimpleMessageListenerContainer(connection);
        listener.setQueueNames(RabbitImportConsumer.PROCESS_QUEUE);
        listener.setPrefetchCount(1);
        listener.setAcknowledgeMode(AcknowledgeMode.MANUAL);
        listener.setMessageListener(consumer);
        listener.start();
        return listener;
    }

    private UUID insertQueuedImport(ImportEvent event) {
        UUID run = UUID.randomUUID();
        jdbc.update("insert into test_runs (id, version, status, opened_at) values (?, 'test', 'OPEN', current_timestamp)", run);
        jdbc.update("""
                insert into test_run_imports (id, run_id, file_name, fingerprint, report_xml, expected_revisions,
                    processing_event_id, status, processing_attempts, submitted_at, updated_at)
                values (?, ?, 'test.xml', repeat('a', 64), convert_to('<testsuite/>', 'UTF8'), '{}'::jsonb,
                    ?, 'QUEUED', 0, current_timestamp, current_timestamp)
                """, event.importId(), run, event.id());
        return run;
    }

    private Instant availableOnDatabase() {
        return jdbc.queryForObject("select clock_timestamp()", OffsetDateTime.class).toInstant()
                .truncatedTo(ChronoUnit.SECONDS);
    }
}
