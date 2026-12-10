package dev.regressionlab.testmanagement.infra.repository.testrun.jpa;

import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "test_runs")
class TestRunJpaEntity {
    @Id
    private UUID id;
    private String version;
    @Enumerated(EnumType.STRING)
    private TestRunStatus status;
    @Column(name = "opened_at")
    private Instant openedAt;
    @Column(name = "closed_at")
    private Instant closedAt;
    @OneToMany(mappedBy = "run", cascade = CascadeType.PERSIST)
    @OrderBy("position ASC")
    private List<TestRunItemJpaEntity> items = new ArrayList<>();

    protected TestRunJpaEntity() {
    }

    TestRunJpaEntity(TestRun run) {
        id = run.id();
        version = run.version();
        status = run.status();
        openedAt = run.openedAt();
        closedAt = run.closedAt();
        run.items().forEach(item -> items.add(new TestRunItemJpaEntity(this, item)));
    }

    void apply(TestRun run) {
        status = run.status();
        closedAt = run.closedAt();
        for (int index = 0; index < items.size(); index++) {
            items.get(index).applyResult(run.items().get(index));
        }
    }

    TestRun toDomain() {
        return new TestRun(id, version, status, openedAt, closedAt,
                items.stream().map(TestRunItemJpaEntity::toDomain).toList());
    }
}
