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
                r.id, r.version, r.status, r.openedAt, r.closedAt, r.decision,
                count(i.id),
                sum(case when i.status = :pending then 1 else 0 end),
                sum(case when i.status = :passed then 1 else 0 end),
                sum(case when i.status = :failed then 1 else 0 end),
                sum(case when i.status = :blocked then 1 else 0 end)
            )
            from TestRunJpaEntity r join r.items i where r.id in :ids
            group by r.id, r.version, r.status, r.openedAt, r.closedAt, r.decision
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
    public PageResult<TestRunOverview> list(TestRunStatus status, String search, PageRequest page) {
        String from = " from TestRunJpaEntity r where 1 = 1"
                + (status == null ? "" : " and r.status = :status")
                + (search == null ? "" : " and locate(lower(:search), lower(r.version)) > 0");
        TypedQuery<Long> count = entityManager.createQuery("select count(r)" + from, Long.class);
        TypedQuery<UUID> ids = entityManager.createQuery(
                "select r.id" + from + " order by r.openedAt desc, r.id desc", UUID.class);
        if (status != null) {
            count.setParameter("status", status);
            ids.setParameter("status", status);
        }
        if (search != null) {
            count.setParameter("search", search);
            ids.setParameter("search", search);
        }
        // Bound the item aggregation to this page, using the same snapshot as the count.
        long total = count.getSingleResult();
        if (page.offset() >= total) {
            return new PageResult<>(List.of(), page, total);
        }
        List<UUID> pageIds = ids.setFirstResult(page.offset()).setMaxResults(page.size()).getResultList();
        List<TestRunOverview> runs = entityManager.createQuery(ROW_QUERY, TestRunRow.class)
                .setParameter("ids", pageIds)
                .setParameter("pending", ExecutionStatus.PENDING)
                .setParameter("passed", ExecutionStatus.PASSED)
                .setParameter("failed", ExecutionStatus.FAILED)
                .setParameter("blocked", ExecutionStatus.BLOCKED)
                .getResultList().stream().map(TestRunRow::toOverview).toList();
        return new PageResult<>(runs, page, total);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TestRun> findForComparison(UUID baselineId, UUID currentId) {
        return entityManager.createQuery("""
                select r from TestRunJpaEntity r join fetch r.items where r.id in :ids
                """, TestRunJpaEntity.class)
                .setParameter("ids", List.of(baselineId, currentId))
                .getResultList().stream().map(TestRunJpaEntity::toDomain).toList();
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
