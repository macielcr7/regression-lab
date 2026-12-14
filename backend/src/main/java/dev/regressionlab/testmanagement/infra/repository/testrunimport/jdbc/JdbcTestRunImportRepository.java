package dev.regressionlab.testmanagement.infra.repository.testrunimport.jdbc;

import dev.regressionlab.testmanagement.application.query.PageRequest;
import dev.regressionlab.testmanagement.application.query.PageResult;
import dev.regressionlab.testmanagement.application.query.TestRunImportQueries;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportError;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportTotals;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.JunitTestResult;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImport;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry;
import dev.regressionlab.testmanagement.domain.repository.testrunimport.TestRunImportRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class JdbcTestRunImportRepository implements TestRunImportRepository, TestRunImportQueries {
    private static final String IMPORT_COLUMNS = """
            id, run_id, file_name, build_url, status, processing_attempts, submitted_at, updated_at,
            next_retry_at, finished_at, totals, error_code
            """;
    private static final TypeReference<Map<UUID, Integer>> REVISIONS = new TypeReference<>() {};

    private final JdbcClient jdbc;
    private final NamedParameterJdbcTemplate batches;
    private final MeterRegistry metrics;
    private final JsonMapper json;

    public JdbcTestRunImportRepository(JdbcClient jdbc, NamedParameterJdbcTemplate batches, JsonMapper json, MeterRegistry metrics) {
        this.metrics = metrics;
        this.jdbc = jdbc;
        this.batches = batches;
        this.json = json;
    }

    @Override
    public void insert(TestRunImport job, UUID eventId, String fingerprint, Input input) {
        jdbc.sql("""
                insert into test_run_imports
                    (requested_by, id, run_id, file_name, build_url, fingerprint, report_xml, expected_revisions,
                     processing_event_id, status, processing_attempts, submitted_at, updated_at)
                values (current_setting('lab.actor'), :id, :runId, :fileName, :buildUrl, :fingerprint, :xml, cast(:revisions as jsonb),
                        :eventId, :status, :attempts, :submittedAt, :updatedAt)
                """)
                .param("id", job.id()).param("runId", job.runId()).param("fileName", job.fileName())
                .param("buildUrl", job.buildUrl(), Types.VARCHAR).param("fingerprint", fingerprint)
                .param("xml", input.xml()).param("revisions", json.writeValueAsString(input.revisions()))
                .param("eventId", eventId).param("status", job.status().name()).param("attempts", job.processingAttempts())
                .param("submittedAt", timestamp(job.submittedAt())).param("updatedAt", timestamp(job.updatedAt()))
                .update();
    }

    @Override
    public Optional<TestRunImport> lockForEvent(UUID id, UUID eventId) {
        return jdbc.sql("select " + IMPORT_COLUMNS + """
                from test_run_imports where id = :id and processing_event_id = :eventId for update
                """).param("id", id).param("eventId", eventId).query(this::mapImport).optional();
    }

    @Override
    public Input readInput(UUID id) {
        return jdbc.sql("select report_xml, expected_revisions from test_run_imports where id = :id")
                .param("id", id)
                .query((row, number) -> new Input(row.getBytes("report_xml"),
                        Map.copyOf(json.readValue(row.getString("expected_revisions"), REVISIONS))))
                .single();
    }

    @Override
    public void save(TestRunImport job, UUID eventId) {
        jdbc.sql("""
                update test_run_imports
                   set status = :status, processing_attempts = :attempts, updated_at = :updatedAt,
                       processing_event_id = :eventId, next_retry_at = :nextRetryAt, finished_at = :finishedAt,
                       totals = cast(:totals as jsonb), error_code = :errorCode,
                       report_xml = case when :terminal then null else report_xml end
                 where id = :id
                """)
                .param("id", job.id()).param("status", job.status().name()).param("attempts", job.processingAttempts())
                .param("updatedAt", timestamp(job.updatedAt())).param("eventId", eventId)
                .param("nextRetryAt", timestamp(job.nextRetryAt()), Types.TIMESTAMP_WITH_TIMEZONE)
                .param("finishedAt", timestamp(job.finishedAt()), Types.TIMESTAMP_WITH_TIMEZONE)
                .param("totals", job.totals() == null ? null : json.writeValueAsString(job.totals()), Types.VARCHAR)
                .param("errorCode", job.error() == null ? null : job.error().code().name(), Types.VARCHAR)
                .param("terminal", job.finishedAt() != null).update();
        if (job.finishedAt() != null) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    metrics.timer("regressionlab.imports.total", "status", job.status().name())
                            .record(Duration.between(job.submittedAt(), job.finishedAt()));
                }
            });
        }
    }

    @Override
    public void saveEntries(UUID id, List<TestRunImportEntry> entries) {
        var arguments = entries.stream().map(entry -> new MapSqlParameterSource()
                .addValue("importId", id).addValue("position", entry.position())
                .addValue("className", entry.className(), Types.VARCHAR)
                .addValue("testName", entry.testName(), Types.VARCHAR)
                .addValue("sourceStatus", entry.sourceStatus().name()).addValue("disposition", entry.disposition().name())
                .addValue("itemId", entry.itemId(), Types.OTHER).addValue("attemptId", entry.attemptId(), Types.OTHER))
                .toArray(SqlParameterSource[]::new);
        batches.batchUpdate("""
                insert into test_run_import_entries
                    (import_id, position, class_name, test_name, source_status, disposition, item_id, attempt_id)
                values (:importId, :position, :className, :testName, :sourceStatus, :disposition, :itemId, :attemptId)
                """, arguments);
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<TestRunImport> list(UUID runId, PageRequest page) {
        long count = jdbc.sql("select count(*) from test_run_imports where run_id = :runId")
                .param("runId", runId).query(Long.class).single();
        var items = jdbc.sql("select " + IMPORT_COLUMNS + """
                from test_run_imports where run_id = :runId
                order by submitted_at desc, id desc limit :size offset :offset
                """)
                .param("runId", runId).param("size", page.size()).param("offset", page.offset())
                .query(this::mapImport).list();
        return new PageResult<>(items, page, count);
    }

    @Override
    public Optional<TestRunImport> find(UUID runId, UUID id) {
        return jdbc.sql("select " + IMPORT_COLUMNS + "from test_run_imports where run_id = :runId and id = :id")
                .param("runId", runId).param("id", id).query(this::mapImport).optional();
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<TestRunImportEntry> entries(UUID importId, TestRunImportEntry.Disposition filter, PageRequest page) {
        String selection = " from test_run_import_entries where import_id = :importId";
        var params = new MapSqlParameterSource("importId", importId);
        if (filter != null) {
            selection += " and disposition = :disposition";
            params.addValue("disposition", filter.name());
        }
        long count = jdbc.sql("select count(*)" + selection).paramSource(params).query(Long.class).single();
        params.addValue("size", page.size()).addValue("offset", page.offset());
        var entries = jdbc.sql("select position, class_name, test_name, source_status, disposition, item_id, attempt_id"
                + selection + " order by position limit :size offset :offset")
                .paramSource(params)
                .query((row, number) -> new TestRunImportEntry(row.getInt("position"), row.getString("class_name"),
                        row.getString("test_name"), JunitTestResult.Status.valueOf(row.getString("source_status")),
                        TestRunImportEntry.Disposition.valueOf(row.getString("disposition")),
                        row.getObject("item_id", UUID.class), row.getObject("attempt_id", UUID.class))).list();
        return new PageResult<>(entries, page, count);
    }

    private TestRunImport mapImport(ResultSet row, int number) throws SQLException {
        String totals = row.getString("totals");
        String errorCode = row.getString("error_code");
        return new TestRunImport(row.getObject("id", UUID.class), row.getObject("run_id", UUID.class),
                row.getString("file_name"), row.getString("build_url"), TestRunImport.Status.valueOf(row.getString("status")),
                row.getInt("processing_attempts"), instant(row, "submitted_at"), instant(row, "updated_at"),
                instant(row, "next_retry_at"), instant(row, "finished_at"),
                totals == null ? null : json.readValue(totals, ImportTotals.class),
                errorCode == null ? null : ImportError.Code.valueOf(errorCode).problem());
    }

    private static Instant instant(ResultSet row, String name) throws SQLException {
        var value = row.getObject(name, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime timestamp(Instant value) {
        return value == null ? null : value.atOffset(ZoneOffset.UTC);
    }
}
