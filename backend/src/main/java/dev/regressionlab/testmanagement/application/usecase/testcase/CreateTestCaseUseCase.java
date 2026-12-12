package dev.regressionlab.testmanagement.application.usecase.testcase;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.IdempotentWrite;
import dev.regressionlab.testmanagement.application.RequestFingerprint;
import dev.regressionlab.testmanagement.application.port.IdempotencyStore;
import dev.regressionlab.testmanagement.application.query.TestCaseQueries;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseContent;
import dev.regressionlab.testmanagement.domain.repository.testcase.TestCaseRepository;
import java.time.Clock;
import java.util.stream.Stream;

public final class CreateTestCaseUseCase {
    private final TestCaseRepository repository;
    private final TestCaseQueries queries;
    private final IdempotentWrite writes;
    private final Clock clock;

    public CreateTestCaseUseCase(TestCaseRepository repository, TestCaseQueries queries, IdempotentWrite writes, Clock clock) {
        this.repository = repository;
        this.queries = queries;
        this.writes = writes;
        this.clock = clock;
    }

    public IdempotentWrite.Result<TestCase> execute(TestCaseContent content, IdempotencyStore.Key key) {
        String fingerprint = RequestFingerprint.of(
                Stream.concat(Stream.of(content.title(), content.expectedResult()),
                        Stream.concat(content.steps().stream(), Stream.of(
                                content.automationRef() == null ? null : content.automationRef().className(),
                                content.automationRef() == null ? null : content.automationRef().testName())))
                        .toList());
        return writes.execute(key, fingerprint, () -> {
            TestCase testCase = TestCase.create(content, clock.instant());
            repository.save(testCase);
            return testCase;
        }, TestCase::id, id -> queries.findById(id).orElseThrow(ApplicationException::caseNotFound));
    }
}
