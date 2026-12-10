package dev.regressionlab.config;

import dev.regressionlab.testmanagement.application.IdempotentWrite;
import dev.regressionlab.testmanagement.application.port.IdempotencyStore;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import dev.regressionlab.testmanagement.application.query.TestCaseQueries;
import dev.regressionlab.testmanagement.application.query.TestRunQueries;
import dev.regressionlab.testmanagement.application.query.TestRunAttemptQueries;
import dev.regressionlab.testmanagement.application.usecase.testcase.ArchiveTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.CreateTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.GetTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.ListTestCasesUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.UpdateTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.CloseTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.GetTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.ListTestRunAttemptsUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.ListTestRunsUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.OpenTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.RecordTestResultUseCase;
import dev.regressionlab.testmanagement.domain.repository.testcase.TestCaseRepository;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunRepository;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunAttemptRepository;
import dev.regressionlab.testmanagement.infra.transaction.SpringTransactionRunner;
import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration(proxyBeanMethods = false)
class TestManagementConfiguration {
    @Bean
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.of(1, ChronoUnit.MICROS));
    }

    @Bean
    TransactionRunner transactions(TransactionTemplate template) {
        return new SpringTransactionRunner(template);
    }

    @Bean
    IdempotentWrite idempotentWrite(TransactionRunner transactions, IdempotencyStore store) {
        return new IdempotentWrite(transactions, store);
    }

    @Bean
    CreateTestCaseUseCase createTestCase(TestCaseRepository repository, TestCaseQueries queries,
                                        IdempotentWrite writes, Clock clock) {
        return new CreateTestCaseUseCase(repository, queries, writes, clock);
    }

    @Bean
    UpdateTestCaseUseCase updateTestCase(TestCaseRepository repository, TransactionRunner transactions, Clock clock) {
        return new UpdateTestCaseUseCase(repository, transactions, clock);
    }

    @Bean
    ArchiveTestCaseUseCase archiveTestCase(TestCaseRepository repository, TransactionRunner transactions, Clock clock) {
        return new ArchiveTestCaseUseCase(repository, transactions, clock);
    }

    @Bean
    GetTestCaseUseCase getTestCase(TestCaseQueries queries) {
        return new GetTestCaseUseCase(queries);
    }

    @Bean
    ListTestCasesUseCase listTestCases(TestCaseQueries queries) {
        return new ListTestCasesUseCase(queries);
    }

    @Bean
    OpenTestRunUseCase openTestRun(TestCaseRepository cases, TestRunRepository runs,
                                   TestRunQueries queries, IdempotentWrite writes, Clock clock) {
        return new OpenTestRunUseCase(cases, runs, queries, writes, clock);
    }

    @Bean
    GetTestRunUseCase getTestRun(TestRunQueries queries) {
        return new GetTestRunUseCase(queries);
    }

    @Bean
    ListTestRunsUseCase listTestRuns(TestRunQueries queries) {
        return new ListTestRunsUseCase(queries);
    }

    @Bean
    RecordTestResultUseCase recordTestResult(TestRunRepository repository, TestRunAttemptRepository attempts,
                                             TestRunQueries queries, IdempotentWrite writes, Clock clock) {
        return new RecordTestResultUseCase(repository, attempts, queries, writes, clock);
    }

    @Bean
    ListTestRunAttemptsUseCase listTestRunAttempts(TestRunQueries runs, TestRunAttemptQueries attempts) {
        return new ListTestRunAttemptsUseCase(runs, attempts);
    }

    @Bean
    CloseTestRunUseCase closeTestRun(TestRunRepository repository, TransactionRunner transactions, Clock clock) {
        return new CloseTestRunUseCase(repository, transactions, clock);
    }
}
