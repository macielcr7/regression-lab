package dev.regressionlab.testmanagement.infra.repository.testrunimport.jdbc;

import dev.regressionlab.testmanagement.application.port.ImportOutbox;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportEvent;
import dev.regressionlab.testmanagement.infra.telemetry.ImportTracing;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcImportOutbox implements ImportOutbox {
    private final JdbcClient jdbc;

    public JdbcImportOutbox(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void append(ImportEvent event) {
        ImportTracing.correlate(event.importId(), event.id());
        jdbc.sql("""
                insert into outbox_events (trace_parent, event_id, import_id, type, processing_attempt, available_at, failure_code)
                values (:trace, :eventId, :importId, :type, :attempt, :availableAt, :failureCode)
                """)
                .param("trace", ImportTracing.parent(), Types.VARCHAR)
                .param("eventId", event.id())
                .param("importId", event.importId())
                .param("type", event.type().name())
                .param("attempt", event.processingAttempt())
                .param("availableAt", event.availableAt().atOffset(ZoneOffset.UTC))
                .param("failureCode", event.failureCode(), Types.VARCHAR)
                .update();
    }

    public Optional<Lease> claim() {
        UUID token = UUID.randomUUID();
        return jdbc.sql("""
                with candidate as (
                    select event_id from outbox_events
                    where published_at is null
                      and coalesce(next_publish_at, available_at) <= statement_timestamp()
                      and (lease_until is null or lease_until <= statement_timestamp())
                    order by coalesce(next_publish_at, available_at), event_id
                    limit 1 for update skip locked
                )
                update outbox_events as event
                   set lease_token = :token,
                       lease_until = clock_timestamp() + interval '30 seconds',
                       publish_attempts = publish_attempts + 1
                  from candidate
                 where event.event_id = candidate.event_id
                returning event.*
                """)
                .param("token", token)
                .query((row, number) -> new Lease(new ImportEvent(
                        row.getObject("event_id", UUID.class),
                        row.getObject("import_id", UUID.class),
                        row.getInt("processing_attempt"),
                        ImportEvent.Type.valueOf(row.getString("type")),
                        row.getObject("available_at", OffsetDateTime.class).toInstant(),
                        row.getString("failure_code")), token, row.getInt("publish_attempts"),
                        row.getInt("schema_version"), row.getString("trace_parent")))
                .optional();
    }

    public boolean markPublished(Lease lease) {
        return updateLease(lease, """
                update outbox_events
                set published_at = clock_timestamp(), next_publish_at = null, lease_token = null, lease_until = null
                """).update() == 1;
    }

    public boolean reschedule(Lease lease) {
        int delaySeconds = switch (lease.publishAttempts()) {
            case 1 -> 5;
            case 2 -> 10;
            case 3 -> 20;
            default -> 30;
        };
        return updateLease(lease, """
                update outbox_events
                set next_publish_at = greatest(available_at, clock_timestamp() + make_interval(secs => :delaySeconds)),
                    lease_token = null, lease_until = null
                """).param("delaySeconds", delaySeconds).update() == 1;
    }

    private JdbcClient.StatementSpec updateLease(Lease lease, String update) {
        return jdbc.sql(update + """
                where event_id = :eventId and published_at is null
                  and lease_token = :token and lease_until > clock_timestamp()
                """)
                .param("eventId", lease.event().id())
                .param("token", lease.token());
    }

    public record Lease(ImportEvent event, UUID token, int publishAttempts, int schemaVersion, String traceParent) {
    }
}
