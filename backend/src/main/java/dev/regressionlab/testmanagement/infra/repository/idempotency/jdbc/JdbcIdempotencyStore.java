package dev.regressionlab.testmanagement.infra.repository.idempotency.jdbc;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.port.IdempotencyStore;
import java.sql.SQLException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcIdempotencyStore implements IdempotencyStore {
    private final JdbcClient jdbc;

    public JdbcIdempotencyStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Completed> reserve(Key key, String fingerprint) {
        String previousTimeout = jdbc.sql("select current_setting('lock_timeout')").query(String.class).single();
        setLockTimeout("5s");
        int inserted;
        try {
            inserted = scoped("""
                    insert into idempotency_records (method, path, request_key, fingerprint, actor_ref)
                    values (:method, :path, :key, :fingerprint, current_setting('lab.actor'))
                    on conflict (method, path, request_key) do nothing
                    """, key).param("fingerprint", fingerprint).update();
        } catch (DataAccessException error) {
            if (error.getMostSpecificCause() instanceof SQLException sql && "55P03".equals(sql.getSQLState())) {
                throw ApplicationException.writeRetryable();
            }
            throw error;
        }
        setLockTimeout(previousTimeout);

        if (inserted == 1) {
            return Optional.empty();
        }
        // Read committed takes a new snapshot after a concurrent reservation finishes.
        return Optional.of(scoped("""
                select fingerprint, resource_id,
                       coalesce(actor_ref, 'demo') = current_setting('lab.actor') as same_actor
                from idempotency_records
                where method = :method and path = :path and request_key = :key
                """, key).query((row, number) -> {
                    if (!row.getBoolean("same_actor")) throw ApplicationException.idempotencyKeyReused();
                    return new Completed(row.getString("fingerprint"), row.getObject("resource_id", UUID.class));
                }).single());
    }

    @Override
    public void complete(Key key, UUID resourceId) {
        int updated = scoped("""
                update idempotency_records set resource_id = :resourceId
                where method = :method and path = :path and request_key = :key and resource_id is null
                """, key).param("resourceId", resourceId).update();
        if (updated != 1) {
            throw new IllegalStateException("The write has no pending idempotency reservation.");
        }
    }

    private void setLockTimeout(String timeout) {
        jdbc.sql("select set_config('lock_timeout', :timeout, true)").param("timeout", timeout).query(String.class).single();
    }

    private JdbcClient.StatementSpec scoped(String sql, Key key) {
        return jdbc.sql(sql).param("method", key.method()).param("path", key.path()).param("key", key.value());
    }
}
