package dev.regressionlab.testmanagement.infra.repository.testcase.jpa;

import dev.regressionlab.testmanagement.application.query.PageRequest;
import dev.regressionlab.testmanagement.application.query.PageResult;
import dev.regressionlab.testmanagement.application.query.TestCaseQueries;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseStatus;
import dev.regressionlab.testmanagement.domain.repository.testcase.TestCaseRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaTestCaseRepository implements TestCaseRepository, TestCaseQueries {
    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Optional<TestCase> findByIdForUpdate(UUID id) {
        return Optional.ofNullable(entityManager.find(TestCaseJpaEntity.class, id, LockModeType.PESSIMISTIC_WRITE))
                .map(TestCaseJpaEntity::toDomain);
    }

    @Override
    public List<TestCase> findAllByIdForUpdate(List<UUID> ids) {
        return entityManager.createQuery("""
                select c from TestCaseJpaEntity c where c.id in :ids order by c.id
                """, TestCaseJpaEntity.class)
                .setParameter("ids", ids)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList().stream().map(TestCaseJpaEntity::toDomain).toList();
    }

    @Override
    public void save(TestCase testCase) {
        TestCaseJpaEntity row = entityManager.find(TestCaseJpaEntity.class, testCase.id());
        if (row == null) {
            entityManager.persist(new TestCaseJpaEntity(testCase));
        } else {
            row.apply(testCase);
        }
    }

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResult<TestCase> list(TestCaseStatus status, PageRequest page) {
        long count = entityManager.createQuery("""
                select count(c) from TestCaseJpaEntity c where c.status = :status
                """, Long.class).setParameter("status", status).getSingleResult();
        List<TestCase> cases = entityManager.createQuery("""
                select c from TestCaseJpaEntity c where c.status = :status order by c.createdAt desc, c.id desc
                """, TestCaseJpaEntity.class)
                .setParameter("status", status)
                .setFirstResult(page.offset())
                .setMaxResults(page.size())
                .getResultList().stream().map(TestCaseJpaEntity::toDomain).toList();
        return new PageResult<>(cases, page, count);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TestCase> findById(UUID id) {
        return Optional.ofNullable(entityManager.find(TestCaseJpaEntity.class, id)).map(TestCaseJpaEntity::toDomain);
    }
}
