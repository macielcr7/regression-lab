package dev.regressionlab.config;

import dev.regressionlab.testmanagement.application.IdempotentWrite;
import dev.regressionlab.testmanagement.application.port.CurrentActor;
import dev.regressionlab.testmanagement.application.port.IdempotencyStore;
import dev.regressionlab.testmanagement.application.port.ImportOutbox;
import dev.regressionlab.testmanagement.application.port.JunitReportReader;
import dev.regressionlab.testmanagement.application.port.QualityGateStore;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import dev.regressionlab.testmanagement.application.query.TestCaseQueries;
import dev.regressionlab.testmanagement.application.query.TestRunAttemptQueries;
import dev.regressionlab.testmanagement.application.query.TestRunImportQueries;
import dev.regressionlab.testmanagement.application.query.TestRunQueries;
import dev.regressionlab.testmanagement.application.usecase.qualitygate.GetQualityGateUseCase;
import dev.regressionlab.testmanagement.application.usecase.qualitygate.UpdateQualityGatePolicyUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.ArchiveTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.CreateTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.GetTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.ListTestCasesUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.UpdateTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.CloseTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.CompareTestRunsUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.GetTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.ListTestRunAttemptsUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.ListTestRunsUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.OpenTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.RecordTestResultUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.GetTestRunImportUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.ListTestRunImportEntriesUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.ListTestRunImportsUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.ProcessTestRunImportUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.SubmitTestRunImportUseCase;
import dev.regressionlab.testmanagement.domain.repository.testcase.TestCaseRepository;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunAttemptRepository;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunRepository;
import dev.regressionlab.testmanagement.domain.repository.testrunimport.TestRunImportRepository;
import dev.regressionlab.testmanagement.infra.transaction.SpringTransactionRunner;
import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration(proxyBeanMethods = false)
class TestManagementConfiguration {
    @Bean
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.of(1, ChronoUnit.MICROS));
    }

    @Bean
    TransactionRunner transactions(TransactionTemplate template, CurrentActor actor, JdbcClient jdbc) {
        return new SpringTransactionRunner(template, actor, jdbc);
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
                                   TestRunQueries queries, IdempotentWrite writes, Clock clock, QualityGateStore gates) {
        return new OpenTestRunUseCase(cases, runs, queries, writes, clock, gates);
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
    CompareTestRunsUseCase compareTestRuns(TestRunQueries queries) {
        return new CompareTestRunsUseCase(queries);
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
    CloseTestRunUseCase closeTestRun(TestRunRepository repository, TransactionRunner transactions, Clock clock, QualityGateStore store, GetQualityGateUseCase gates) {
        return new CloseTestRunUseCase(repository, transactions, clock, store, gates);
    }

    @Bean
    SubmitTestRunImportUseCase submitTestRunImport(TestRunRepository runs, TestRunImportRepository imports,
                                                   TestRunImportQueries queries, ImportOutbox outbox,
                                                   IdempotentWrite writes, Clock clock) {
        return new SubmitTestRunImportUseCase(runs, imports, queries, outbox, writes, clock);
    }

    @Bean
    ProcessTestRunImportUseCase processTestRunImport(TestRunImportRepository imports, TestRunRepository runs,
                                                     TestRunAttemptRepository attempts, JunitReportReader reader,
                                                     ImportOutbox outbox, TransactionRunner transactions, Clock clock) {
        return new ProcessTestRunImportUseCase(imports, runs, attempts, reader, outbox, transactions, clock);
    }

    @Bean
    GetTestRunImportUseCase getTestRunImport(TestRunQueries runs, TestRunImportQueries queries) {
        return new GetTestRunImportUseCase(runs, queries);
    }

    @Bean
    ListTestRunImportsUseCase listTestRunImports(TestRunQueries runs, TestRunImportQueries queries) {
        return new ListTestRunImportsUseCase(runs, queries);
    }

    @Bean
    ListTestRunImportEntriesUseCase listTestRunImportEntries(GetTestRunImportUseCase detail, TestRunImportQueries queries) {
        return new ListTestRunImportEntriesUseCase(detail, queries);
    }

    @Bean
    GetQualityGateUseCase getGate(QualityGateStore store, TestRunQueries runs, TransactionRunner transactions, Clock clock) {
        return new GetQualityGateUseCase(store, runs, transactions, clock);
    }

    @Bean
    UpdateQualityGatePolicyUseCase updatePolicy(QualityGateStore store, TransactionRunner transactions) {
        return new UpdateQualityGatePolicyUseCase(store, transactions);
    }
}
