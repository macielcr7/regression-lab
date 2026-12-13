package dev.regressionlab.testmanagement.infra.repository.testrun.jdbc;

import dev.regressionlab.testmanagement.application.query.PageRequest;
import dev.regressionlab.testmanagement.application.query.PageResult;
import dev.regressionlab.testmanagement.application.query.TestRunAttemptQueries;
import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunAttempt;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunAttemptRepository;
import java.sql.Types;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JdbcTestRunAttemptRepository implements TestRunAttemptRepository, TestRunAttemptQueries {
    private final JdbcClient jdbc;

    public JdbcTestRunAttemptRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(TestRunAttempt attempt) {
        jdbc.sql("""
                insert into test_run_attempts
                    (id, run_item_id, number, status, note, defect_url, recorded_at, origin, import_id)
                values (:id, :itemId, :number, :status, :note, :defectUrl, :recordedAt, :origin, :importId)
                """)
                .param("id", attempt.id())
                .param("itemId", attempt.itemId())
                .param("number", attempt.number())
                .param("status", attempt.status().name())
                .param("note", attempt.note(), Types.VARCHAR)
                .param("defectUrl", attempt.defectUrl(), Types.VARCHAR)
                .param("recordedAt", attempt.recordedAt().atOffset(ZoneOffset.UTC))
                .param("origin", attempt.origin().name())
                .param("importId", attempt.importId(), Types.OTHER)
                .update();
    }

    @Override
    public boolean itemBelongsToRun(UUID runId, UUID itemId) {
        return jdbc.sql("select exists(select 1 from test_run_items where id = :itemId and run_id = :runId)")
                .param("itemId", itemId).param("runId", runId).query(Boolean.class).single();
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<HistoryEntry> list(UUID itemId, PageRequest page) {
        long count = jdbc.sql("select count(*) from test_run_attempts where run_item_id = :itemId")
                .param("itemId", itemId).query(Long.class).single();
        List<HistoryEntry> attempts = jdbc.sql("""
                select a.id, a.number, a.status, a.note, a.defect_url, a.recorded_at, a.origin, a.import_id, i.build_url
                from test_run_attempts a left join test_run_imports i on i.id = a.import_id
                where a.run_item_id = :itemId
                order by a.number desc limit :size offset :offset
                """)
                .param("itemId", itemId).param("size", page.size()).param("offset", page.offset())
                .query((row, rowNumber) -> new HistoryEntry(new TestRunAttempt(
                        row.getObject("id", UUID.class), itemId, row.getInt("number"),
                        ExecutionStatus.valueOf(row.getString("status")), row.getString("note"),
                        row.getString("defect_url"), row.getObject("recorded_at", OffsetDateTime.class).toInstant(),
                        TestRunAttempt.Origin.valueOf(row.getString("origin")),
                        row.getObject("import_id", UUID.class)), row.getString("build_url")))
                .list();
        return new PageResult<>(attempts, page, count);
    }
}
