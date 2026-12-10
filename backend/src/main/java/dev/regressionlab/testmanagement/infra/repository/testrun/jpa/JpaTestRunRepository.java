package dev.regressionlab.testmanagement.infra.repository.testrun.jpa;

import dev.regressionlab.testmanagement.application.query.PageRequest;
import dev.regressionlab.testmanagement.application.query.PageResult;
import dev.regressionlab.testmanagement.application.query.TestRunOverview;
import dev.regressionlab.testmanagement.application.query.TestRunQueries;
import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaTestRunRepository implements TestRunRepository, TestRunQueries {
    private static final String ROW_QUERY = """
            select new dev.regressionlab.testmanagement.infra.repository.testrun.jpa.TestRunRow(
                r.id, r.version, r.status, r.openedAt, r.closedAt,
                count(i.id),
                sum(case when i.status = :pending then 1 else 0 end),
                sum(case when i.status = :passed then 1 else 0 end),
                sum(case when i.status = :failed then 1 else 0 end),
                sum(case when i.status = :blocked then 1 else 0 end)
            )
            from TestRunJpaEntity r join r.items i %s
            group by r.id, r.version, r.status, r.openedAt, r.closedAt
            order by r.openedAt desc, r.id desc
            """;

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Optional<TestRun> findByIdForUpdate(UUID id) {
        // Acquire the root row lock before loading its items.
        return Optional.ofNullable(entityManager.find(TestRunJpaEntity.class, id, LockModeType.PESSIMISTIC_WRITE))
                .map(TestRunJpaEntity::toDomain);
    }

    @Override
    public void save(TestRun run) {
        TestRunJpaEntity row = entityManager.find(TestRunJpaEntity.class, run.id());
        if (row == null) {
            entityManager.persist(new TestRunJpaEntity(run));
        } else {
            row.apply(run);
        }
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<TestRunOverview> list(TestRunStatus status, PageRequest page) {
        String filter = status == null ? "" : "where r.status = :status";
        TypedQuery<Long> count = entityManager.createQuery("select count(r) from TestRunJpaEntity r " + filter, Long.class);
        TypedQuery<TestRunRow> rows = entityManager.createQuery(ROW_QUERY.formatted(filter), TestRunRow.class)
                .setParameter("pending", ExecutionStatus.PENDING)
                .setParameter("passed", ExecutionStatus.PASSED)
                .setParameter("failed", ExecutionStatus.FAILED)
                .setParameter("blocked", ExecutionStatus.BLOCKED);
        if (status != null) {
            count.setParameter("status", status);
            rows.setParameter("status", status);
        }
        List<TestRunOverview> runs = rows.setFirstResult(page.offset()).setMaxResults(page.size())
                .getResultList().stream().map(TestRunRow::toOverview).toList();
        return new PageResult<>(runs, page, count.getSingleResult());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TestRun> findById(UUID id) {
        return entityManager.createQuery("""
                select r from TestRunJpaEntity r join fetch r.items where r.id = :id
                """, TestRunJpaEntity.class)
                .setParameter("id", id).getResultList().stream().findFirst().map(TestRunJpaEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean exists(UUID id) {
        return entityManager.createQuery("select count(r) from TestRunJpaEntity r where r.id = :id", Long.class)
                .setParameter("id", id).getSingleResult() > 0;
    }
}
