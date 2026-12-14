package dev.regressionlab.config;

import dev.regressionlab.testmanagement.application.usecase.testrunimport.ProcessTestRunImportUseCase;
import dev.regressionlab.testmanagement.infra.messaging.testrunimport.ImportEnvelopeCodec;
import dev.regressionlab.testmanagement.infra.messaging.testrunimport.RabbitImportConsumer;
import dev.regressionlab.testmanagement.infra.messaging.testrunimport.RabbitImportOutboxPublisher;
import dev.regressionlab.testmanagement.infra.repository.testrunimport.jdbc.JdbcImportOutbox;
import dev.regressionlab.testmanagement.infra.telemetry.ImportTracing;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.time.Duration;
import java.util.List;
import org.springframework.amqp.core.AcknowledgeMode;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.SimpleMessageListenerContainer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.EnableScheduling;
import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
@Profile({"api", "worker"})
class ImportMessagingConfiguration {
    @Bean
    MeterBinder readinessMetrics(ObjectProvider<HealthEndpoint> endpoint) {
        return registry -> Gauge.builder("regressionlab.ready", endpoint, source -> {
            var readiness = source.getObject().healthForPath("readiness");
            return readiness != null && "UP".equals(readiness.getStatus().getCode()) ? 1 : 0;
        }).strongReference(true).register(registry);
    }

    @Bean
    Declarables importRoutes() {
        DirectExchange processExchange = new DirectExchange(RabbitImportOutboxPublisher.PROCESS_EXCHANGE);
        DirectExchange failedExchange = new DirectExchange(RabbitImportOutboxPublisher.FAILED_EXCHANGE);
        Queue processing = QueueBuilder.durable(RabbitImportConsumer.PROCESS_QUEUE)
                .deadLetterExchange(failedExchange.getName())
                .deadLetterRoutingKey(RabbitImportOutboxPublisher.FAILED_ROUTE)
                .build();
        Queue deadLetters = QueueBuilder.durable(RabbitImportConsumer.FAILED_QUEUE).build();
        return new Declarables(processExchange, failedExchange, processing, deadLetters,
                BindingBuilder.bind(processing).to(processExchange).with(RabbitImportOutboxPublisher.PROCESS_ROUTE),
                BindingBuilder.bind(deadLetters).to(failedExchange).with(RabbitImportOutboxPublisher.FAILED_ROUTE));
    }

    @Bean
    ImportEnvelopeCodec importEnvelopeCodec(ObjectMapper json) {
        return new ImportEnvelopeCodec(json);
    }

    @Configuration(proxyBeanMethods = false)
    @Profile("api")
    @EnableScheduling
    static class PublisherConfiguration {
        @Bean
        RabbitImportOutboxPublisher importOutboxPublisher(JdbcImportOutbox outbox, RabbitTemplate template,
                                                            ImportEnvelopeCodec codec, ImportTracing tracing, MeterRegistry metrics) {
            return new RabbitImportOutboxPublisher(outbox, template, codec, tracing, metrics);
        }

        @Bean
        MeterBinder importOutboxMetrics(JdbcClient jdbc) {
            return registry -> {
                Gauge.builder("regressionlab.imports.outbox.overdue.seconds", jdbc, client -> client.sql("""
                        select greatest(0, extract(epoch from statement_timestamp() - min(available_at)))
                        from outbox_events where published_at is null and available_at <= statement_timestamp()
                        """).query(Double.class).single()).register(registry);
                Gauge.builder("regressionlab.imports.outbox.pending", jdbc, client -> client.sql("""
                        select count(*) from outbox_events where published_at is null
                        """).query(Long.class).single()).register(registry);
                Gauge.builder("regressionlab.imports.outbox.oldest.seconds", jdbc, client -> client.sql("""
                        select coalesce(extract(epoch from clock_timestamp() - min(created_at)), 0)
                        from outbox_events where published_at is null
                        """).query(Double.class).single()).register(registry);
            };
        }
    }

    @Configuration(proxyBeanMethods = false)
    @Profile("worker")
    static class ConsumerConfiguration {
        @Bean
        SimpleMessageListenerContainer importListener(ConnectionFactory connectionFactory,
                                                       ProcessTestRunImportUseCase process, ImportEnvelopeCodec codec,
                                                       MeterRegistry metrics, ImportTracing tracing,
                                                       @Value("${regression-lab.import-messaging.recovery-delay}") Duration recoveryDelay) {
            if (recoveryDelay.isZero() || recoveryDelay.isNegative()) {
                throw new IllegalArgumentException("Import recovery delay must be positive.");
            }
            var listener = new SimpleMessageListenerContainer(connectionFactory);
            listener.setQueueNames(RabbitImportConsumer.PROCESS_QUEUE);
            listener.setAcknowledgeMode(AcknowledgeMode.MANUAL);
            listener.setPrefetchCount(1);
            listener.setMissingQueuesFatal(false);
            listener.setPossibleAuthenticationFailureFatal(false);
            listener.setRecoveryInterval(recoveryDelay.toMillis());
            listener.setMessageListener(new RabbitImportConsumer(process, codec, recoveryDelay, metrics, tracing));
            return listener;
        }

        @Bean
        HealthIndicator importConsumerHealthIndicator(SimpleMessageListenerContainer importListener) {
            return () -> {
                int active = importListener.getActiveConsumerCount();
                return (active > 0 ? Health.up() : Health.down()).withDetail("consumers", active).build();
            };
        }

        @Bean
        MeterBinder importStateMetrics(JdbcClient jdbc) {
            return registry -> {
                for (String status : List.of("QUEUED", "PROCESSING", "RETRY_SCHEDULED", "COMPLETED", "REJECTED", "FAILED")) {
                    Gauge.builder("regressionlab.imports.jobs", jdbc, client -> client.sql("""
                            select count(*) from test_run_imports where status = :status
                            """).param("status", status).query(Long.class).single())
                            .tag("status", status).register(registry);
                }
                Gauge.builder("regressionlab.imports.logical.retries", jdbc, client -> client.sql("""
                        select coalesce(sum(greatest(processing_attempts - 1, 0)
                            + case when status = 'RETRY_SCHEDULED' then 1 else 0 end), 0)
                        from test_run_imports
                        """).query(Long.class).single()).register(registry);
            };
        }
    }
}
