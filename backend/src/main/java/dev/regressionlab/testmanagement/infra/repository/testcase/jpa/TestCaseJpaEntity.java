package dev.regressionlab.testmanagement.infra.repository.testcase.jpa;

import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import dev.regressionlab.testmanagement.domain.entity.testcase.AutomationReference;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "test_cases")
class TestCaseJpaEntity {
    @Id
    private UUID id;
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
    private TestCaseStatus status;
    @Column(name = "created_at")
    private Instant createdAt;
    @Column(name = "updated_at")
    private Instant updatedAt;
    private long revision;

    protected TestCaseJpaEntity() {
    }

    TestCaseJpaEntity(TestCase testCase) {
        id = testCase.id();
        createdAt = testCase.createdAt();
        apply(testCase);
    }

    void apply(TestCase testCase) {
        title = testCase.content().title();
        steps = testCase.content().steps();
        expectedResult = testCase.content().expectedResult();
        AutomationReference automationRef = testCase.content().automationRef();
        automationClassName = automationRef == null ? null : automationRef.className();
        automationTestName = automationRef == null ? null : automationRef.testName();
        status = testCase.status();
        updatedAt = testCase.updatedAt();
        revision = testCase.revision();
    }

    TestCase toDomain() {
        AutomationReference automationRef = automationClassName == null ? null
                : new AutomationReference(automationClassName, automationTestName);
        return new TestCase(id, new TestCaseContent(title, steps, expectedResult, automationRef),
                status, createdAt, updatedAt, revision);
    }
}
