package dev.regressionlab.testmanagement.infra.repository.qualitygate.jdbc;

import dev.regressionlab.testmanagement.application.port.QualityGateStore;
import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGateEvaluation;
import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGatePolicy;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class JdbcQualityGateStore implements QualityGateStore {
    private final JdbcClient jdbc;
    private final JsonMapper json;

    public JdbcQualityGateStore(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public QualityGatePolicy current() {
        return revision(jdbc.sql("select revision from active_quality_policy").query(Long.class).single());
    }

    @Override
    public QualityGatePolicy lockCurrent() {
        return revision(jdbc.sql("select revision from active_quality_policy for update").query(Long.class).single());
    }

    @Override
    public QualityGatePolicy revision(long revision) {
        return jdbc.sql("select * from quality_policies where revision = :revision")
                .param("revision", revision)
                .query((r, i) -> new QualityGatePolicy(revision, r.getInt("min_pass_percent"), r.getInt("max_blocked"),
                        r.getInt("max_regressions"), r.getBoolean("require_baseline"))).single();
    }

    @Override
    public boolean hasClosedRun() {
        return jdbc.sql("select exists(select 1 from test_runs where status='CLOSED')").query(Boolean.class).single();
    }

    @Override
    public void publish(QualityGatePolicy policy) {
        jdbc.sql("""
                insert into quality_policies(revision,min_pass_percent,max_blocked,max_regressions,require_baseline,published_by)
                values(:revision,:minimum,:blocked,:regressions,:required,current_setting('lab.actor'))
                """).param("revision", policy.revision()).param("minimum", policy.minPassPercent())
                .param("blocked", policy.maxBlocked()).param("regressions", policy.maxRegressions())
                .param("required", policy.requireBaseline()).update();
        jdbc.sql("update active_quality_policy set revision=:revision").param("revision", policy.revision()).update();
    }

    @Override
    public int activeImports(UUID runId) {
        return jdbc.sql("""
                select count(*) from test_run_imports where run_id=:id
                and status in ('QUEUED','PROCESSING','RETRY_SCHEDULED')
                """).param("id", runId).query(Integer.class).single();
    }

    @Override
    public QualityGateEvaluation report(UUID runId) {
        String snapshot = jdbc.sql("select gate_report::text from test_runs where id=:id")
                .param("id", runId).query(String.class).single();
        return json.readValue(snapshot, QualityGateEvaluation.class);
    }

    @Override
    public void save(QualityGateEvaluation evaluation) {
        int rows = jdbc.sql("""
                update test_runs set gate_report=cast(:report as jsonb),closed_by=current_setting('lab.actor')
                where id=:id and gate_report is null
                """).param("id", evaluation.runId()).param("report", json.writeValueAsString(evaluation)).update();
        if (rows != 1) throw new IllegalStateException("Expected one new final decision.");
    }
}
