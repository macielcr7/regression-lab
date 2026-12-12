package dev.regressionlab.testmanagement.infra.repository.testrun.jpa;

import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import dev.regressionlab.testmanagement.domain.entity.testcase.AutomationReference;
import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunItem;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "test_run_items")
class TestRunItemJpaEntity {
    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id")
    private TestRunJpaEntity run;
    @Column(name = "case_id")
    private UUID caseId;
    private int position;
    private String title;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private List<String> steps;
    @Column(name = "expected_result")
    private String expectedResult;
    @Column(name = "automation_class_name")
    private String automationClassName;
    @Column(name = "automation_test_name")
    private String automationTestName;
    @Enumerated(EnumType.STRING)
    private ExecutionStatus status;
    private String note;
    @Column(name = "recorded_at")
    private Instant recordedAt;
    @Column(name = "attempt_count")
    private int attemptCount;

    protected TestRunItemJpaEntity() {
    }

    TestRunItemJpaEntity(TestRunJpaEntity run, TestRunItem item) {
        this.run = run;
        id = item.id();
        caseId = item.caseId();
        position = item.position();
        title = item.snapshot().title();
        steps = item.snapshot().steps();
        expectedResult = item.snapshot().expectedResult();
        AutomationReference automationRef = item.automationRef();
        automationClassName = automationRef == null ? null : automationRef.className();
        automationTestName = automationRef == null ? null : automationRef.testName();
        applyResult(item);
    }

    void applyResult(TestRunItem item) {
        status = item.status();
        note = item.note();
        recordedAt = item.recordedAt();
        attemptCount = item.attemptCount();
    }

    TestRunItem toDomain() {
        AutomationReference automationRef = automationClassName == null ? null
                : new AutomationReference(automationClassName, automationTestName);
        return new TestRunItem(id, caseId, position,
                new TestCaseContent(title, steps, expectedResult, automationRef),
                status, note, recordedAt, attemptCount);
    }
}
