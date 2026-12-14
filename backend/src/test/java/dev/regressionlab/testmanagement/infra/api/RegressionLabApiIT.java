package dev.regressionlab.testmanagement.infra.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.port.IdempotencyStore;
import dev.regressionlab.testmanagement.application.port.ImportOutbox;
import dev.regressionlab.testmanagement.application.port.JunitReportReader;
import dev.regressionlab.testmanagement.application.port.TransactionRunner;
import dev.regressionlab.testmanagement.application.usecase.testcase.ArchiveTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.CloseTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.OpenTestRunCommand;
import dev.regressionlab.testmanagement.application.usecase.testrun.OpenTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.RecordTestResultCommand;
import dev.regressionlab.testmanagement.application.usecase.testrun.RecordTestResultUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.ProcessTestRunImportUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.SubmitTestRunImportCommand;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.SubmitTestRunImportUseCase;
import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRun;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportEvent;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunAttemptRepository;
import dev.regressionlab.testmanagement.domain.repository.testrun.TestRunRepository;
import dev.regressionlab.testmanagement.domain.repository.testrunimport.TestRunImportRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class RegressionLabApiIT {
    private static final String CASES = "/api/v1/test-cases";
    private static final String RUNS = "/api/v1/test-runs";
    private static final UUID UNKNOWN = UUID.fromString("99999999-9999-4999-8999-999999999999");

    @Container
    private static final PostgreSQLContainer DATABASE = new PostgreSQLContainer("postgres:18.7-alpine");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    @Autowired private MockMvc mvc;
    @Autowired private JsonMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransactionTemplate transactions;
    @Autowired private ArchiveTestCaseUseCase archiveCase;
    @Autowired private OpenTestRunUseCase openRun;
    @Autowired private RecordTestResultUseCase recordResult;
    @Autowired private CloseTestRunUseCase closeRun;
    @Autowired private ProcessTestRunImportUseCase processImport;
    @Autowired private SubmitTestRunImportUseCase submitImport;
    @Autowired private TestRunImportRepository importStore;
    @Autowired private TestRunRepository runStore;
    @Autowired private TestRunAttemptRepository attemptStore;
    @Autowired private ImportOutbox outbox;
    @Autowired private TransactionRunner transactionRunner;
    @Autowired private JunitReportReader junitReader;
    private OpenApiAssertions contract;

    @BeforeEach
    void clearTables() throws Exception {
        jdbc.execute("""
                truncate test_run_import_entries, outbox_events, test_run_imports, test_run_attempts,
                         test_run_items, test_runs, test_cases, idempotency_records, audit_effects
                """);
        jdbc.update("update active_quality_policy set revision=1");
        jdbc.update("delete from quality_policies where revision > 1");
        contract = new OpenApiAssertions();
    }

    @Test
    void createsAndListsAnOpenRunInTheOrderOfSelection() throws Exception {
        UUID first = createCase("First");
        UUID second = createCase("Second");
        JsonNode opened = body(open("v1.2.0", List.of(second, first)).andExpect(status().isCreated())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(header().string("Location", startsWith(RUNS + "/")))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.closedAt").value((Object) null))
                .andExpect(jsonPath("$.summary.pending").value(2))
                .andExpect(jsonPath("$.items[0].caseId").value(second.toString()))
                .andExpect(jsonPath("$.items[0].position").value(1))
                .andExpect(jsonPath("$.items[0].status").value("PENDING"))
                .andExpect(jsonPath("$.items[1].caseId").value(first.toString())));
        UUID runId = id(opened);
        mvc.perform(get(RUNS + "/" + runId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.openedAt").isString())
                .andExpect(jsonPath("$.items[0].steps[0]").value("First step"));

        open("v1.2.0", List.of(first)).andExpect(status().isCreated());
        mvc.perform(get(RUNS).param("status", "OPEN").param("size", "1").param("page", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].id").value(runId.toString()))
                .andExpect(jsonPath("$.items[0].summary.pending").value(2))
                .andExpect(jsonPath("$.totalPages").value(2));
        mvc.perform(get(RUNS + "/" + UNKNOWN)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEST_RUN_NOT_FOUND"));
    }

    @Test
    void rejectsInvalidOrUnavailableSelectionsAtomically() throws Exception {
        UUID available = createCase("Available");
        UUID archived = createCase("Archived");
        archive(archived, caseTag(archived)).andExpect(status().isOk());
        assertValidation(open(" ", List.of(available)));
        assertValidation(open("a".repeat(65), List.of(available)));
        assertValidation(open("v1", List.of()));
        assertValidation(open("v1", List.of(available, available)));
        assertValidation(open("v1", List.of("1-1-1-1-1")));
        assertValidation(open("v1", java.util.stream.IntStream.range(0, 51).mapToObj(i -> UUID.randomUUID()).toList()));
        open("v1", List.of(UNKNOWN, available, archived))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("TEST_CASE_UNAVAILABLE"))
                .andExpect(jsonPath("$.unavailableCaseIds[0]").value(UNKNOWN.toString()))
                .andExpect(jsonPath("$.unavailableCaseIds[1]").value(archived.toString()));
        mvc.perform(get(RUNS)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void editsAndArchivesTheCatalogWhilePreservingPastSnapshots() throws Exception {
        UUID caseId = createCase("Original");
        String originalTag = caseTag(caseId);
        UUID oldRun = id(body(open("v1", List.of(caseId)).andExpect(status().isCreated())));
        String updatedTag = update(caseId, "Edited", originalTag)
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(caseId.toString()))
                .andReturn().getResponse().getHeader("ETag");
        assertThat(updatedTag).isNotEqualTo(originalTag).isEqualTo(caseTag(caseId));
        UUID newRun = id(body(open("v2", List.of(caseId)).andExpect(status().isCreated())));
        archive(caseId, originalTag).andExpect(status().isPreconditionFailed());
        JsonNode archived = body(archive(caseId, updatedTag).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED")));
        String archivedTag = caseTag(caseId);
        archive(caseId, archivedTag).andExpect(status().isOk()).andExpect(header().string("ETag", archivedTag))
                .andExpect(jsonPath("$.updatedAt").value(archived.path("updatedAt").asString()));
        mvc.perform(get(CASES)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(CASES).param("status", "ARCHIVED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(caseId.toString()));
        mvc.perform(get(CASES + "/" + caseId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Edited"));
        mvc.perform(get(RUNS + "/" + oldRun)).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].title").value("Original"));
        mvc.perform(get(RUNS + "/" + newRun)).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].title").value("Edited"));
        update(caseId, "Retry", archivedTag)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TEST_CASE_ARCHIVED"));
    }

    @Test
    void validatesTextTypesFieldsAndPagination() throws Exception {
        assertValidation(createCaseJson("{\"title\":123,\"steps\":[\"Step\"],\"expectedResult\":\"Okay\"}", UUID.randomUUID()));
        assertValidation(createCaseJson("{\"title\":\"Case\",\"steps\":[false],\"expectedResult\":\"Okay\"}", UUID.randomUUID()));
        assertValidation(createCaseJson("{\"title\":\"\",\"steps\":[\"Step\"],\"expectedResult\":\"Okay\"}", UUID.randomUUID()));
        assertValidation(createCaseJson("{\"title\":\"Case\",\"steps\":[],\"expectedResult\":\"Okay\"}", UUID.randomUUID()));
        assertValidation(createCaseJson("{\"title\":\"Case\",\"steps\":[\"Step\"],\"expectedResult\":\" \"}", UUID.randomUUID()));
        mvc.perform(post(CASES).contentType(MediaType.TEXT_PLAIN).content("plain"))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        assertValidation(mvc.perform(get(CASES).param("page", "100001")));
        assertValidation(mvc.perform(get(CASES).param("size", "51")));
        assertValidation(mvc.perform(get(CASES).param("status", "PENDING")));
        assertValidation(mvc.perform(get(CASES + "/bad-id")));
        mvc.perform(get(CASES + "/" + UNKNOWN)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEST_CASE_NOT_FOUND"));
        update(UNKNOWN, "Missing", WriteHeaders.caseTag(UNKNOWN, 1))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("TEST_CASE_NOT_FOUND"));
        archive(UNKNOWN, WriteHeaders.caseTag(UNKNOWN, 1)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEST_CASE_NOT_FOUND"));
    }

    @Test
    void recordsCorrectsClosesAndFindsHistory() throws Exception {
        JsonNode run = body(open("v1", List.of(createCase("Case"))).andExpect(status().isCreated()));
        UUID runId = id(run);
        JsonNode pending = run.path("items").get(0);
        UUID itemId = id(pending);
        assertThat(pending.path("status").asString()).isEqualTo("PENDING");
        assertThat(pending.path("attemptCount").asInt()).isZero();
        assertThat(pending.path("resultEtag").asString()).isEqualTo(WriteHeaders.resultTag(itemId, 0));
        history(runId, itemId).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0))
                .andExpect(jsonPath("$.items").isEmpty());
        mvc.perform(post(RUNS + "/" + runId + "/close")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TEST_RUN_PENDING_ITEMS"));
        for (String result : List.of("FAILED", "BLOCKED")) {
            record(runId, itemId, result, " ").andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("RESULT_NOTE_REQUIRED"));
        }
        assertValidation(record(runId, itemId, "PENDING", ""));
        assertValidation(record(runId, itemId, "PASSED", "x".repeat(1001)));
        record(runId, itemId, "FAILED", "Low discount", "https://example.com/defeitos/42",
                itemTag(runId, itemId), UUID.randomUUID()).andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.failed").value(1));
        var retryKey = UUID.randomUUID();
        var retryTag = itemTag(runId, itemId);
        JsonNode corrected = body(record(runId, itemId, "BLOCKED", " Waiting ", null, retryTag, retryKey)
                .andExpect(status().isOk()).andExpect(jsonPath("$.summary.failed").value(0))
                .andExpect(jsonPath("$.summary.blocked").value(1))
                .andExpect(jsonPath("$.items[0].note").value("Waiting")));
        record(runId, itemId, "BLOCKED", "Waiting", null, retryTag, retryKey).andExpect(status().isOk())
                .andExpect(header().string(WriteHeaders.IDEMPOTENCY_REPLAYED, "true"))
                .andExpect(jsonPath("$.items[0].recordedAt").value(corrected.path("items").get(0).path("recordedAt").asString()));
        record(runId, itemId, "PASSED", "").andExpect(status().isOk()).andExpect(jsonPath("$.summary.passed").value(1));
        history(runId, itemId).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].number").value(3))
                .andExpect(jsonPath("$.items[2].defectUrl").value("https://example.com/defeitos/42"))
                .andExpect(jsonPath("$.items[2].status").value("FAILED"));

        JsonNode closed = body(mvc.perform(post(RUNS + "/" + runId + "/close")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED")).andExpect(jsonPath("$.summary.pending").value(0)));
        mvc.perform(post(RUNS + "/" + runId + "/close")).andExpect(status().isOk())
                .andExpect(jsonPath("$.closedAt").value(closed.path("closedAt").asString()));
        record(runId, itemId, "PASSED", "").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TEST_RUN_CLOSED"));
        record(runId, itemId, "BLOCKED", "Waiting", null, retryTag, retryKey).andExpect(status().isOk())
                .andExpect(header().string(WriteHeaders.IDEMPOTENCY_REPLAYED, "true"))
                .andExpect(jsonPath("$.status").value("CLOSED"));
        history(runId, itemId).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(3));
        mvc.perform(get(RUNS).param("status", "CLOSED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].summary.passed").value(1));
        mvc.perform(get(RUNS).param("status", "OPEN")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void checksItemOwnershipBeforeRecording() throws Exception {
        UUID firstCase = createCase("Case");
        JsonNode first = body(open("v1", List.of(firstCase)).andExpect(status().isCreated()));
        JsonNode second = body(open("v2", List.of(firstCase)).andExpect(status().isCreated()));
        UUID firstItem = id(first.path("items").get(0));
        record(id(second), firstItem, "PASSED", "").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEST_RUN_ITEM_NOT_FOUND"));
        record(UNKNOWN, firstItem, "PASSED", "").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEST_RUN_NOT_FOUND"));
        history(id(second), firstItem).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEST_RUN_ITEM_NOT_FOUND"));
    }

    @Test
    void serializesResultAndCloseInEitherLockOrder() throws Exception {
        UUID firstCase = createCase("Case");
        var first = openDirect("v1", firstCase);
        inLockOrder(() -> recordDirect(first, ExecutionStatus.PASSED, null), () -> closeRun.execute(first.id()),
                reply -> assertThat(reply.status()).isEqualTo(TestRunStatus.CLOSED));

        var second = recordDirect(openDirect("v2", firstCase), ExecutionStatus.PASSED, null);
        inLockOrderExpectingConflict(() -> closeRun.execute(second.id()), () -> recordDirect(second, ExecutionStatus.FAILED, "Late"),
                DomainException.Code.TEST_RUN_CLOSED);
        mvc.perform(get(RUNS + "/" + second.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].status").value("PASSED"));
    }

    @Test
    void openingAfterAnArchiveWaitsAndRejectsTheUnavailableCase() throws Exception {
        UUID caseId = createCase("Case");
        withHeldTransaction(() -> archiveCase.execute(caseId, 1), () -> openDirect("v1", caseId),
                future -> assertThatThrownBy(() -> future.get(10, TimeUnit.SECONDS))
                        .isInstanceOfSatisfying(ExecutionException.class, failure -> {
                            assertThat(failure.getCause()).isInstanceOfSatisfying(ApplicationException.class, error -> {
                                assertThat(error.code()).isEqualTo(ApplicationException.Code.TEST_CASE_UNAVAILABLE);
                                assertThat(error.unavailableCaseIds()).containsExactly(caseId);
                            });
                        }));
        mvc.perform(get(RUNS)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void rejectsSecondWriteFromSameRevision() throws Exception {
        UUID caseId = createCase("Original");
        String revision = caseTag(caseId);
        CountDownLatch start = new CountDownLatch(1);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = pool.submit(() -> {
                await(start);
                return update(caseId, "First edit", revision).andReturn().getResponse();
            });
            var second = pool.submit(() -> {
                await(start);
                return update(caseId, "Second edit", revision).andReturn().getResponse();
            });
            start.countDown();
            var responses = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
            assertThat(responses).extracting(response -> response.getStatus()).containsExactlyInAnyOrder(200, 412);
            var winner = responses.stream().filter(response -> response.getStatus() == 200).findFirst().orElseThrow();
            checked(get(CASES + "/" + caseId))
                    .andExpect(jsonPath("$.title").value(json.readTree(winner.getContentAsByteArray()).path("title").asString()))
                    .andExpect(header().string("ETag", winner.getHeader("ETag")));
            assertThat(winner.getHeader("ETag")).isNotEqualTo(revision);
        }
    }

    @Test
    void requiresSingleStrongTag() throws Exception {
        UUID caseId = createCase("Case");
        JsonNode run = body(open("v1", List.of(caseId)));
        UUID runId = id(run);
        UUID itemId = id(run.path("items").get(0));
        for (String tag : new String[]{null, "*", "W/\"weak\"", "\"one\", \"two\""}) {
            String code = tag == null ? "PRECONDITION_REQUIRED" : "INVALID_PRECONDITION";
            int http = tag == null ? 428 : 400;
            var edit = put(CASES + "/" + caseId).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(caseContent("New")));
            var archive = post(CASES + "/" + caseId + "/archive");
            var record = put(resultPath(runId, itemId)).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"status\":\"PASSED\"}");
            for (var request : List.of(edit, archive, record)) {
                if (tag != null) request.header("If-Match", tag);
                checked(request).andExpect(status().is(http)).andExpect(jsonPath("$.code").value(code));
            }
        }
    }

    @Test
    void replaysConfirmedCreationsAndRejectsAChangedPayload() throws Exception {
        UUID key = UUID.randomUUID();
        var first = createCaseJson(json.writeValueAsString(caseContent("  Case  ")), key)
                .andExpect(status().isCreated()).andExpect(header().string(WriteHeaders.IDEMPOTENCY_REPLAYED, "false"))
                .andReturn().getResponse();
        createCaseJson(json.writeValueAsString(caseContent("Case")), key).andExpect(status().isCreated())
                .andExpect(header().string(WriteHeaders.IDEMPOTENCY_REPLAYED, "true"))
                .andExpect(header().string("Location", first.getHeader("Location")));
        createCaseJson(json.writeValueAsString(caseContent("Edited")), key).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        checked(get(CASES)).andExpect(jsonPath("$.totalElements").value(1));
        UUID caseId = id(json.readTree(first.getContentAsByteArray()));
        UUID second = createCase("Second");
        var created = open("v2", List.of(caseId, second), key)
                .andExpect(status().isCreated()).andReturn().getResponse();
        open(" v2 ", List.of(caseId, second), key).andExpect(status().isCreated())
                .andExpect(header().string(WriteHeaders.IDEMPOTENCY_REPLAYED, "true"))
                .andExpect(header().string("Location", created.getHeader("Location")));
        open("v2", List.of(second, caseId), key).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        checked(get(RUNS)).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void convergesConcurrentCreations() throws Exception {
        UUID caseId = createCase("Case");
        UUID key = UUID.randomUUID();
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            java.util.concurrent.Callable<org.springframework.mock.web.MockHttpServletResponse> create = () -> {
                await(start);
                return open("same", List.of(caseId), key).andExpect(status().isCreated()).andReturn().getResponse();
            };
            var first = executor.submit(create);
            var second = executor.submit(create);
            start.countDown();
            var a = first.get(10, TimeUnit.SECONDS);
            var b = second.get(10, TimeUnit.SECONDS);
            assertThat(a.getHeader("Location")).isEqualTo(b.getHeader("Location"));
            assertThat(List.of(a.getHeader(WriteHeaders.IDEMPOTENCY_REPLAYED), b.getHeader(WriteHeaders.IDEMPOTENCY_REPLAYED)))
                    .containsExactlyInAnyOrder("false", "true");
        }
        checked(get(RUNS)).andExpect(jsonPath("$.totalElements").value(1));
        assertThat(jdbc.queryForObject("select count(*) from idempotency_records where request_key = ? and resource_id is not null",
                Long.class, key)).isEqualTo(1);
    }

    @Test
    void releasesClaimWhenWriteRollsBackAndValidatesKey() throws Exception {
        UUID key = UUID.randomUUID();
        UUID caseId = createCase("Case");
        open("v1", List.of(caseId, UNKNOWN), key).andExpect(status().isUnprocessableContent());
        assertThat(jdbc.queryForObject("select count(*) from idempotency_records where request_key = ?", Long.class, key)).isZero();
        open("v1", List.of(caseId), key).andExpect(status().isCreated())
                .andExpect(header().string(WriteHeaders.IDEMPOTENCY_REPLAYED, "false"));
        for (String malformed : new String[]{null, "invalid", "99999999-9999-1999-8999-999999999999"}) {
            var request = post(RUNS).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("version", "v1", "caseIds", List.of(caseId))));
            if (malformed != null) request.header(WriteHeaders.IDEMPOTENCY_KEY, malformed);
            checked(request).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(malformed == null ? "IDEMPOTENCY_KEY_REQUIRED" : "INVALID_IDEMPOTENCY_KEY"));
        }
    }

    @Test
    void returnsRetryableTimeoutOnClaim() throws Exception {
        UUID caseId = createCase("Case");
        UUID key = UUID.randomUUID();
        CountDownLatch held = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<?> first = executor.submit(() -> transactions.executeWithoutResult(transaction -> {
                jdbc.update("insert into idempotency_records (method, path, request_key, fingerprint) values (?, ?, ?, ?)",
                        "POST", RUNS, key, "a".repeat(64));
                held.countDown();
                await(release);
                transaction.setRollbackOnly();
            }));
            try {
                await(held);
                open("v1", List.of(caseId), key).andExpect(status().isServiceUnavailable())
                        .andExpect(header().string("Retry-After", "1"))
                        .andExpect(jsonPath("$.code").value("WRITE_RETRYABLE"));
            } finally {
                release.countDown();
            }
            first.get(10, TimeUnit.SECONDS);
        }
        open("v1", List.of(caseId), key).andExpect(status().isCreated());
    }

    @Test
    void returnsFieldErrorsForInvalidTextAndDefectUrl() throws Exception {
        for (String payload : List.of(
                "{\"title\":\"Case\\u0000x\",\"steps\":[\"Step\"],\"expectedResult\":\"Okay\"}",
                "{\"title\":\"Case\\uD800\",\"steps\":[\"Step\"],\"expectedResult\":\"Okay\"}",
                "{\"title\":\"\\u00a0\",\"steps\":[\"Step\"],\"expectedResult\":\"Okay\"}")) {
            createCaseJson(payload, UUID.randomUUID()).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                    .andExpect(jsonPath("$.fieldErrors[0].field").value("title"));
        }
        checked(get(CASES)).andExpect(jsonPath("$.totalElements").value(0));
        JsonNode run = body(open("v1", List.of(createCase("Case"))));
        UUID runId = id(run);
        UUID itemId = id(run.path("items").get(0));
        record(runId, itemId, "PASSED", null, "ftp://example.com/defeito/1", itemTag(runId, itemId), UUID.randomUUID())
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("defectUrl"));
        record(runId, itemId, "BLOCKED", "\u00a0").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("RESULT_NOTE_REQUIRED"));
        history(runId, itemId).andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void checksRevisionPerItemAndPaginatesAttemptsNewestFirst() throws Exception {
        JsonNode run = body(open("v1", List.of(createCase("First"), createCase("Second"))));
        UUID runId = id(run);
        UUID first = id(run.path("items").get(0));
        UUID second = id(run.path("items").get(1));
        String firstTag = itemTag(runId, first);
        String secondTag = itemTag(runId, second);
        record(runId, first, "PASSED", null, null, firstTag, UUID.randomUUID())
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[1].resultEtag").value(secondTag));
        record(runId, first, "PASSED", null, null, firstTag, UUID.randomUUID()).andExpect(status().isPreconditionFailed());
        record(runId, second, "PASSED", null, null, secondTag, UUID.randomUUID()).andExpect(status().isOk());

        String secondAttemptTag = itemTag(runId, first);
        UUID key = UUID.randomUUID();
        record(runId, first, "PASSED", null, null, secondAttemptTag, key).andExpect(status().isOk());
        record(runId, first, "PASSED", null, null, secondAttemptTag, key).andExpect(status().isOk())
                .andExpect(header().string(WriteHeaders.IDEMPOTENCY_REPLAYED, "true"));
        checked(get(resultPath(runId, first).replace("/result", "/attempts")).param("size", "1").param("page", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[0].number").value(1));
    }

    @Test
    void reconcilesJUnitWithoutReplacingAConcurrentManualResult() throws Exception {
        UUID first = createLinkedCase("Valid coupon", "appliesValidCoupon");
        UUID second = createLinkedCase("Expired coupon", "rejectsExpiredCoupon");
        var run = body(open("v-import", List.of(first, second)));
        UUID runId = id(run);
        UUID firstItem = id(run.path("items").get(0));
        UUID secondItem = id(run.path("items").get(1));
        UUID key = UUID.randomUUID();
        byte[] report = junitFixture();
        var accepted = body(upload(runId, key, report, "checkout.xml", "https://example.com/42")
                .andExpect(status().isAccepted()).andExpect(header().string("Idempotency-Replayed", "false"))
                .andExpect(header().string("Location", startsWith(importPath(runId) + "/")))
                .andExpect(jsonPath("$.status").value("QUEUED")));
        UUID job = id(accepted);
        var event = processingEvent(job, 1);
        var location = importPath(runId) + "/" + job;

        record(runId, firstItem, "PASSED", "Manual result").andExpect(status().isOk());
        processImport.execute(event);
        processImport.execute(event);
        checked(get(location)).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.processingAttempts").value(1))
                .andExpect(jsonPath("$.totals.total").value(4))
                .andExpect(jsonPath("$.totals.conflicts").value(1))
                .andExpect(jsonPath("$.totals.applied").value(1))
                .andExpect(jsonPath("$.totals.unmatched").value(1))
                .andExpect(jsonPath("$.totals.skipped").value(1));
        checked(get(location + "/entries").param("disposition", "CONFLICT").param("size", "1"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].itemId").value(firstItem.toString()))
                .andExpect(jsonPath("$.items[0].attemptId").value((Object) null));
        history(runId, secondItem).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.items[0].origin").value("IMPORTED"))
                .andExpect(jsonPath("$.items[0].importId").value(job.toString()))
                .andExpect(jsonPath("$.items[0].buildUrl").value("https://example.com/42"))
                .andExpect(jsonPath("$.items[0].status").value("FAILED"));
        history(runId, firstItem).andExpect(jsonPath("$.items[0].note").value("Manual result"));
        assertThat(jdbc.queryForObject("select report_xml is null from test_run_imports where id = ?",
                Boolean.class, job)).isTrue();

        closeRun.execute(runId);
        upload(runId, key, report, "renamed.xml", "https://example.com/42").andExpect(status().isAccepted())
                .andExpect(header().string("Idempotency-Replayed", "true"))
                .andExpect(header().string("Location", location))
                .andExpect(jsonPath("$.fileName").value("checkout.xml"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        upload(runId, key, report, "checkout.xml", "https://example.com/99").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        upload(runId, UUID.randomUUID(), report, "checkout.xml", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TEST_RUN_CLOSED"));
        UUID otherRun = id(body(open("v-other", List.of(second))));
        checked(get(importPath(otherRun) + "/" + job)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEST_RUN_IMPORT_NOT_FOUND"));
    }

    @Test
    void validatesMultipartAndRollsBackAnUnacceptedImport() throws Exception {
        UUID runId = id(body(open("v-upload", List.of(createCase("Case")))));
        var path = importPath(runId);
        checked(multipart(path).header(WriteHeaders.IDEMPOTENCY_KEY, UUID.randomUUID()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("file"));
        checked(multipart(path)
                .file(new MockMultipartFile("file", "a.xml", "text/xml", junitFixture()))
                .file(new MockMultipartFile("file", "b.xml", "text/xml", junitFixture()))
                .header(WriteHeaders.IDEMPOTENCY_KEY, UUID.randomUUID()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("file"));
        upload(runId, UUID.randomUUID(), junitFixture(), "checkout.xml", "file:///report.xml")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("buildUrl"));
        upload(runId, UUID.randomUUID(), new byte[SubmitTestRunImportCommand.MAX_FILE_BYTES + 1], "large.xml", null)
                .andExpect(status().is(413)).andExpect(jsonPath("$.code").value("IMPORT_PAYLOAD_TOO_LARGE"));
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        checked(multipart(path).file(new MockMultipartFile("file", "image.png", "image/png", new byte[]{1}))
                .header(WriteHeaders.IDEMPOTENCY_KEY, UUID.randomUUID()))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        UUID key = UUID.randomUUID();
        upload(UNKNOWN, key, junitFixture(), "checkout.xml", null).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select count(*) from idempotency_records where request_key = ?", Long.class, key))
                .isZero();
        assertThat(jdbc.queryForObject("select count(*) from test_run_imports", Long.class)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from outbox_events", Long.class)).isZero();

        byte[] report = junitFixture();
        checked(multipart(path).file(new MockMultipartFile("file", "checkout.xml", "text/xml", report)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"));
        checked(multipart(path).file(new MockMultipartFile("file", "checkout.xml", "text/xml", report))
                .header(WriteHeaders.IDEMPOTENCY_KEY, "bad-key"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_IDEMPOTENCY_KEY"));
        transactions.executeWithoutResult(tx -> {
            submitImport.execute(new SubmitTestRunImportCommand(runId, "checkout.xml", null, report),
                    new IdempotencyStore.Key("POST", path, key));
            tx.setRollbackOnly();
        });
        assertThat(jdbc.queryForObject("select count(*) from outbox_events", Long.class)).isZero();
        upload(runId, key, report, "checkout.xml", null).andExpect(status().isAccepted())
                .andExpect(header().string("Idempotency-Replayed", "false"));
    }

    @Test
    void convergesConcurrentUploadsIntoOneJobAndOutboxEvent() throws Exception {
        UUID runId = id(body(open("v-upload", List.of(createCase("Case")))));
        UUID key = UUID.randomUUID();
        byte[] report = junitFixture();
        var start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            java.util.concurrent.Callable<List<String>> write = () -> {
                await(start);
                var response = upload(runId, key, report, "checkout.xml", null)
                        .andExpect(status().isAccepted()).andReturn().getResponse();
                return List.of(response.getHeader("Location"), response.getHeader("Idempotency-Replayed"));
            };
            var one = executor.submit(write);
            var two = executor.submit(write);
            start.countDown();
            var first = one.get(10, TimeUnit.SECONDS);
            var second = two.get(10, TimeUnit.SECONDS);
            assertThat(first.getFirst()).isEqualTo(second.getFirst());
            assertThat(List.of(first.getLast(), second.getLast())).containsExactlyInAnyOrder("false", "true");
        }
        checked(get(importPath(runId))).andExpect(jsonPath("$.totalElements").value(1));
        assertThat(jdbc.queryForObject("select count(*) from outbox_events", Long.class)).isEqualTo(1L);
    }

    @Test
    void rejectsInvalidReportsAndAClosureBeforeApplication() throws Exception {
        UUID caseId = createLinkedCase("Checkout", "appliesValidCoupon");
        var run = body(open("v-upload", List.of(caseId)));
        UUID runId = id(run);
        UUID item = id(run.path("items").get(0));
        UUID malformed = id(body(upload(runId, UUID.randomUUID(), "<testsuite>".getBytes(StandardCharsets.UTF_8),
                "invalid.xml", null).andExpect(status().isAccepted())));
        processImport.execute(processingEvent(malformed, 1));
        checked(get(importPath(runId) + "/" + malformed)).andExpect(jsonPath("$.error.code").value("JUNIT_XML_INVALID"))
                .andExpect(jsonPath("$.status").value("REJECTED"));

        UUID afterClose = id(body(upload(runId, UUID.randomUUID(), junitFixture(), "checkout.xml", null)));
        record(runId, item, "PASSED", null).andExpect(status().isOk());
        closeRun.execute(runId);
        processImport.execute(processingEvent(afterClose, 1));
        checked(get(importPath(runId) + "/" + afterClose)).andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.error.code").value("TEST_RUN_CLOSED"));
        history(runId, item).andExpect(jsonPath("$.totalElements").value(1));
        assertThat(jdbc.queryForObject("select count(*) from outbox_events where type = 'FAILED'", Long.class)).isZero();
    }

    @Test
    void classifiesAmbiguitiesAndConcurrentDeliveriesApplyOnlyOnce() throws Exception {
        UUID first = createLinkedCase("First shared case", "shared");
        UUID second = createLinkedCase("Second shared case", "shared");
        UUID duplicate = createLinkedCase("Duplicate in report", "duplicate");
        UUID selected = createLinkedCase("Single match", "selected");
        var run = body(open("v-concurrent", List.of(first, second, duplicate, selected)));
        UUID runId = id(run);
        UUID selectedItem = id(run.path("items").get(3));
        byte[] report = """
                <testsuite>
                  <testcase classname="CheckoutTest" name="shared"/>
                  <testcase classname="CheckoutTest" name="duplicate"/>
                  <testcase classname="CheckoutTest" name="duplicate"/>
                  <testcase name="missingClass"/>
                  <testcase classname="CheckoutTest" name="selected"/>
                </testsuite>
                """.getBytes(StandardCharsets.UTF_8);
        UUID job = id(body(upload(runId, UUID.randomUUID(), report, "checkout.xml", null)));
        var event = processingEvent(job, 1);
        var readers = new CountDownLatch(2);
        var parallelProcess = new ProcessTestRunImportUseCase(importStore, runStore, attemptStore, xml -> {
            readers.countDown();
            await(readers);
            return junitReader.read(xml);
        }, outbox, transactionRunner, Clock.systemUTC());
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var a = executor.submit(() -> parallelProcess.execute(event));
            var b = executor.submit(() -> parallelProcess.execute(event));
            a.get(10, TimeUnit.SECONDS);
            b.get(10, TimeUnit.SECONDS);
        }
        String location = importPath(runId) + "/" + job;
        checked(get(location)).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.processingAttempts").value(1))
                .andExpect(jsonPath("$.totals.ambiguous").value(3))
                .andExpect(jsonPath("$.totals.invalidIdentity").value(1))
                .andExpect(jsonPath("$.totals.applied").value(1));
        checked(get(location + "/entries").param("disposition", "AMBIGUOUS").param("page", "1").param("size", "2"))
                .andExpect(jsonPath("$.items[0].position").value(3))
                .andExpect(jsonPath("$.totalElements").value(3));
        history(runId, selectedItem).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void persistsRetryScheduleAndOneTerminalEventAfterFourAttempts() throws Exception {
        UUID runId = id(body(open("v-upload", List.of(createCase("Case")))));
        UUID job = id(body(upload(runId, UUID.randomUUID(), junitFixture(), "checkout.xml", null)));
        var location = importPath(runId) + "/" + job;
        int[] waits = {10, 30, 120};
        for (int attempt = 1; attempt <= 4; attempt++) {
            var event = processingEvent(job, attempt);
            var clock = Clock.fixed(event.availableAt().plusSeconds(1), ZoneOffset.UTC);
            var failingProcess = new ProcessTestRunImportUseCase(importStore, runStore, attemptStore,
                    xml -> { throw new IllegalStateException("simulated processing failure"); },
                    outbox, transactionRunner, clock);
            failingProcess.execute(event);
            failingProcess.execute(event);
            checked(get(location)).andExpect(jsonPath("$.processingAttempts").value(attempt));
            if (attempt <= waits.length) {
                checked(get(location)).andExpect(jsonPath("$.status").value("RETRY_SCHEDULED"));
                assertThat(processingEvent(job, attempt + 1).availableAt())
                        .isEqualTo(clock.instant().plusSeconds(waits[attempt - 1]));
            }
        }
        checked(get(location)).andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.error.code").value("IMPORT_PROCESSING_FAILED"))
                .andExpect(jsonPath("$.nextRetryAt").value((Object) null));
        assertThat(jdbc.queryForObject("select count(*) from outbox_events where type = 'FAILED'", Long.class))
                .isEqualTo(1L);
    }

    @Test
    void recoversAReopenedScheduledEventAtItsOriginalTime() throws Exception {
        UUID run = id(body(open("v-recovery", List.of(createLinkedCase("Checkout", "appliesValidCoupon")))));
        UUID job = id(body(upload(run, UUID.randomUUID(), junitFixture(), "checkout.xml", null)));
        var first = processingEvent(job, 1);
        var failing = new ProcessTestRunImportUseCase(importStore, runStore, attemptStore, xml -> {
            throw new IllegalStateException("simulated processing failure");
        }, outbox, transactionRunner, Clock.fixed(first.availableAt().plusSeconds(1), ZoneOffset.UTC));
        failing.execute(first);
        var scheduled = processingEvent(job, 2);
        jdbc.update("update outbox_events set published_at = clock_timestamp() where import_id = ?", job);
        jdbc.execute(Files.readString(Path.of("..", "ops", "recover-import-outbox.sql")));
        assertThat(processingEvent(job, 2)).isEqualTo(scheduled);
        assertThat(jdbc.queryForList("select processing_attempt from outbox_events where published_at is null", Integer.class))
                .containsExactly(2);

        var premature = new ProcessTestRunImportUseCase(importStore, runStore, attemptStore, junitReader, outbox,
                transactionRunner, Clock.fixed(scheduled.availableAt().minusSeconds(1), ZoneOffset.UTC));
        assertThatThrownBy(() -> premature.execute(scheduled)).isInstanceOf(IllegalStateException.class);
        var due = new ProcessTestRunImportUseCase(importStore, runStore, attemptStore, junitReader, outbox,
                transactionRunner, Clock.fixed(scheduled.availableAt(), ZoneOffset.UTC));
        due.execute(first);
        due.execute(scheduled);
        checked(get(importPath(run) + "/" + job)).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.processingAttempts").value(2))
                .andExpect(jsonPath("$.totals.applied").value(1));
    }

    @Test
    void comparesHistoricalSnapshotsAndLatestResultsEvenWhenLabelsRepeat() throws Exception {
        UUID first = createCase("First");
        UUID second = createCase("Changed");
        UUID removed = createCase("Same title");
        JsonNode base = body(open("rc", List.of(first, second, removed)));
        UUID baselineId = id(base);
        record(baselineId, id(base.path("items").get(0)), "PASSED", "").andExpect(status().isOk());
        update(second, "New title", caseTag(second)).andExpect(status().isOk());
        UUID added = createCase("Same title");
        JsonNode current = body(open("rc", List.of(second, first, added)));
        UUID currentId = id(current);
        UUID itemId = id(current.path("items").get(1));
        record(currentId, itemId, "PASSED", "").andExpect(status().isOk());
        record(currentId, itemId, "FAILED", "Latest").andExpect(status().isOk());
        archive(first, caseTag(first)).andExpect(status().isOk());

        checked(get(RUNS + "/" + currentId + "/comparison").param("baselineId", baselineId.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.baseline.id").value(baselineId.toString()))
                .andExpect(jsonPath("$.current.id").value(currentId.toString()))
                .andExpect(jsonPath("$.entries.length()").value(4))
                .andExpect(jsonPath("$.entries[0].change").value("MODIFIED"))
                .andExpect(jsonPath("$.entries[0].changedFields[0]").value("TITLE"))
                .andExpect(jsonPath("$.entries[0].baseline.title").value("Changed"))
                .andExpect(jsonPath("$.entries[1].change").value("REGRESSION"))
                .andExpect(jsonPath("$.entries[1].changedFields").isEmpty())
                .andExpect(jsonPath("$.entries[1].current.attemptCount").value(2))
                .andExpect(jsonPath("$.entries[1].current.note").value("Latest"))
                .andExpect(jsonPath("$.entries[2].change").value("ADDED"))
                .andExpect(jsonPath("$.entries[2].baseline").value((Object) null))
                .andExpect(jsonPath("$.entries[3].change").value("REMOVED"))
                .andExpect(jsonPath("$.entries[3].current").value((Object) null));
    }

    @Test
    void rejectsInvalidAndMissingComparisonRuns() throws Exception {
        UUID run = id(body(open("v1", List.of(createCase("First")))));
        String path = RUNS + "/" + run + "/comparison";
        assertValidation(checked(get(path)));
        assertValidation(checked(get(path).param("baselineId", "not-a-uuid")));
        assertValidation(checked(get(path).param("baselineId", run.toString())));
        checked(get(path).param("baselineId", UNKNOWN.toString())).andExpect(status().isNotFound());
        checked(get(RUNS + "/" + UNKNOWN + "/comparison").param("baselineId", run.toString()))
                .andExpect(status().isNotFound());
    }

    @Test
    void searchesBeforePaginationAndTreatsWildcardCharactersLiterally() throws Exception {
        UUID first = createLinkedCase("Coupon 10%", "rejectsExpiredCoupon");
        UUID another = createCase("Coupon 100");
        UUID older = id(body(open("RC_1", List.of(first, another))));
        open("rc_2", List.of(first));
        open("rcA3", List.of(another));
        checked(get(RUNS).param("q", " Rc_ ").param("size", "1").param("page", "1").param("status", "OPEN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.items[0].id").value(older.toString()))
                .andExpect(jsonPath("$.items[0].summary.total").value(2));
        checked(get(CASES).param("q", "10%")).andExpect(jsonPath("$.totalElements").value(1));
        checked(get(CASES).param("q", "EXPIRED")).andExpect(jsonPath("$.items[0].id").value(first.toString()));
        archive(first, caseTag(first));
        checked(get(CASES).param("q", "CheckoutTest")).andExpect(jsonPath("$.totalElements").value(0));
        checked(get(CASES).param("q", "checkout").param("status", "ARCHIVED"))
                .andExpect(jsonPath("$.totalElements").value(1));
        assertValidation(checked(get(CASES).param("q", "a".repeat(121))));
        assertValidation(checked(get(RUNS).param("q", "a".repeat(121))));
    }

    @Test
    void locksThePolicyAtOpeningAndRejectsStaleEditors() throws Exception {
        String policy = "/api/v1/quality-gate-policy";
        String body = """
                {"minPassPercent":100,"maxBlocked":1,"maxRegressions":1,"requireBaseline":false}
                """;
        String tag = checked(get(policy)).andExpect(status().isOk()).andReturn().getResponse().getHeader("ETag");
        checked(put(policy).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().is(428));
        checked(put(policy).header("If-Match", tag).contentType(MediaType.APPLICATION_JSON)
                .content(body.replace("false", "true"))).andExpect(status().isConflict());
        UUID item = createCase("Test");
        var run = openDirect("Before", item);
        checked(put(policy).header("If-Match", tag).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.revision").value(2));
        checked(put(policy).header("If-Match", tag).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isPreconditionFailed());
        checked(get(RUNS + "/" + run.id() + "/quality-gate")).andExpect(jsonPath("$.policy.revision").value(1))
                .andExpect(jsonPath("$.phase").value("PREVIEW"));
        assertThat(openDirect("After", item).gateRevision()).isEqualTo(2);
    }

    @Test
    void snapshotIsAtomicAndImmutableOnRepeatedClosure() throws Exception {
        var run = recordDirect(openDirect("candidate", createCase("Checkout")), ExecutionStatus.PASSED, null);
        String path = RUNS + "/" + run.id();
        transactions.executeWithoutResult(tx -> {
            closeRun.execute(run.id());
            tx.setRollbackOnly();
        });
        checked(get(path)).andExpect(jsonPath("$.qualityGateDecision").value("PENDING"));
        checked(post(path + "/close")).andExpect(jsonPath("$.qualityGateDecision").value("PASSED"));
        JsonNode first = body(checked(get(path + "/quality-gate")).andExpect(jsonPath("$.phase").value("FINAL"))
                .andExpect(jsonPath("$.decision").value("PASSED")));
        checked(post(path + "/close")).andExpect(jsonPath("$.closedAt").value(first.path("evaluatedAt").asString()));
        assertThat(body(checked(get(path + "/quality-gate")))).isEqualTo(first);
        assertThat(jdbc.queryForObject("select count(*) from audit_effects where operation='test_runs.UPDATE'",
                Integer.class)).isEqualTo(1);
    }

    @Test
    void anActiveUploadFailsTheFinalDecisionEvenWhenDeliveredLater() throws Exception {
        var run = recordDirect(openDirect("run", createCase("Checkout")), ExecutionStatus.PASSED, null);
        UUID job = id(body(upload(run.id(), UUID.randomUUID(), junitFixture(), "sample.xml", null)
                .andExpect(status().isAccepted())));
        String path = RUNS + "/" + run.id();
        checked(post(path + "/close")).andExpect(jsonPath("$.qualityGateDecision").value("FAILED"));
        processImport.execute(processingEvent(job, 1));
        checked(get(path + "/quality-gate")).andExpect(jsonPath("$.activeImports").value(1))
                .andExpect(jsonPath("$.decision").value("FAILED"));
        assertThat(jdbc.queryForObject("select requested_by from test_run_imports where id=?", String.class, job))
                .isEqualTo("demo");
    }

    @Test
    void referenceParticipatesInTheIdempotencyFingerprintAndMustBeClosed() throws Exception {
        UUID item = createCase("Item");
        var base = recordDirect(openDirect("base", item), ExecutionStatus.PASSED, null);
        String payload = json.writeValueAsString(Map.of("caseIds", List.of(item), "version", "candidate",
                "gateBaselineId", base.id()));
        UUID key = UUID.randomUUID();
        checked(post(RUNS).contentType(MediaType.APPLICATION_JSON).header(WriteHeaders.IDEMPOTENCY_KEY, key)
                .content(payload)).andExpect(status().is(422));
        closeRun.execute(base.id());
        var candidate = body(checked(post(RUNS).contentType(MediaType.APPLICATION_JSON)
                .header(WriteHeaders.IDEMPOTENCY_KEY, key).content(payload)).andExpect(status().isCreated()));
        open("candidate", List.of(item), key).andExpect(status().isConflict());
        checked(get(RUNS + "/" + id(candidate) + "/quality-gate")).andExpect(jsonPath("$.baselineId").value(base.id().toString()));
        jdbc.update("update idempotency_records set actor_ref='other' where request_key=?", key);
        checked(post(RUNS).contentType(MediaType.APPLICATION_JSON).header(WriteHeaders.IDEMPOTENCY_KEY, key)
                .content(payload)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
    }

    @Test
    void exposesLocalCapabilitiesWithoutCachingAndWithoutAServiceToken() throws Exception {
        checked(get("/api/v1/session")).andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.mode").value("DEMO")).andExpect(header().doesNotExist("X-CSRF-Token"));
        checked(post("/api/v1/session/logout")).andExpect(status().isNoContent());
    }

    private ImportEvent processingEvent(UUID job, int attempt) {
        return jdbc.queryForObject("""
                select event_id, available_at from outbox_events
                where import_id = ? and type = 'PROCESS' and processing_attempt = ?
                """, (row, number) -> new ImportEvent(row.getObject(1, UUID.class), job, attempt, ImportEvent.Type.PROCESS,
                row.getObject(2, OffsetDateTime.class).toInstant(), null), job, attempt);
    }

    private ResultActions upload(UUID runId, UUID key, byte[] report, String name, String buildUrl) throws Exception {
        var request = multipart(importPath(runId)).file(new MockMultipartFile("file", name, "text/xml", report))
                .header(WriteHeaders.IDEMPOTENCY_KEY, key);
        if (buildUrl != null) {
            request.param("buildUrl", buildUrl);
        }
        return checked(request);
    }

    private static byte[] junitFixture() throws Exception {
        return Files.readAllBytes(Path.of("..", "specs", "v0.3", "examples", "junit-checkout.xml"));
    }

    private static String importPath(UUID runId) {
        return RUNS + "/" + runId + "/imports";
    }

    private UUID createLinkedCase(String title, String automationName) throws Exception {
        var payload = new LinkedHashMap<>(caseContent(title));
        payload.put("automationRef", Map.of("className", "CheckoutTest", "testName", automationName));
        return id(body(createCaseJson(json.writeValueAsString(payload), UUID.randomUUID()).andExpect(status().isCreated())));
    }

    private UUID createCase(String title) throws Exception {
        var response = createCaseJson(json.writeValueAsString(caseContent(title)), UUID.randomUUID())
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn().getResponse();
        UUID id = id(json.readTree(response.getContentAsByteArray()));
        assertThat(response.getHeader("Location")).isEqualTo(CASES + "/" + id);
        return id;
    }

    private static Map<String, Object> caseContent(String title) {
        return Map.of("title", title, "steps", List.of("First step", "Next step"), "expectedResult", "Okay");
    }

    private ResultActions open(String version, List<?> ids) throws Exception {
        return open(version, ids, UUID.randomUUID());
    }

    private ResultActions open(String version, List<?> ids, UUID key) throws Exception {
        return checked(post(RUNS).contentType(MediaType.APPLICATION_JSON).header(WriteHeaders.IDEMPOTENCY_KEY, key)
                .content(json.writeValueAsString(Map.of("version", version, "caseIds", ids))));
    }

    private ResultActions record(UUID runId, UUID itemId, String result, String note) throws Exception {
        return record(runId, itemId, result, note, null, itemTag(runId, itemId), UUID.randomUUID());
    }

    private ResultActions record(UUID runId, UUID itemId, String result, String note, String defectUrl,
                                 String tag, UUID key) throws Exception {
        var input = json.createObjectNode().put("status", result).put("note", note).put("defectUrl", defectUrl);
        return checked(put(resultPath(runId, itemId)).contentType(MediaType.APPLICATION_JSON)
                .header("If-Match", tag).header(WriteHeaders.IDEMPOTENCY_KEY, key)
                .content(json.writeValueAsString(input)));
    }

    private static String resultPath(UUID runId, UUID itemId) {
        return RUNS + "/" + runId + "/items/" + itemId + "/result";
    }

    private ResultActions checked(RequestBuilder request) throws Exception {
        return mvc.perform(request).andDo(contract);
    }

    private ResultActions createCaseJson(String payload, UUID key) throws Exception {
        return checked(post(CASES).contentType(MediaType.APPLICATION_JSON)
                .header(WriteHeaders.IDEMPOTENCY_KEY, key).content(payload));
    }

    private ResultActions update(UUID caseId, String title, String tag) throws Exception {
        return checked(put(CASES + "/" + caseId).contentType(MediaType.APPLICATION_JSON)
                .header("If-Match", tag).content(json.writeValueAsString(caseContent(title))));
    }

    private ResultActions archive(UUID caseId, String tag) throws Exception {
        return checked(post(CASES + "/" + caseId + "/archive").header("If-Match", tag));
    }

    private String caseTag(UUID caseId) throws Exception {
        return checked(get(CASES + "/" + caseId)).andExpect(status().isOk()).andReturn().getResponse().getHeader("ETag");
    }

    private String itemTag(UUID runId, UUID itemId) throws Exception {
        for (JsonNode item : body(checked(get(RUNS + "/" + runId))).path("items")) {
            if (id(item).equals(itemId)) {
                return item.path("resultEtag").asString();
            }
        }
        return WriteHeaders.resultTag(itemId, 0);
    }

    private ResultActions history(UUID runId, UUID itemId) throws Exception {
        return checked(get(RUNS + "/" + runId + "/items/" + itemId + "/attempts"));
    }

    private TestRun openDirect(String version, UUID caseId) {
        return openRun.execute(new OpenTestRunCommand(version, List.of(caseId)),
                new IdempotencyStore.Key("POST", RUNS, UUID.randomUUID())).current();
    }

    private TestRun recordDirect(TestRun run, ExecutionStatus status, String note) {
        var item = run.items().getFirst();
        var command = new RecordTestResultCommand(run.id(), item.id(), status, note, null,
                WriteHeaders.resultTag(item.id(), item.attemptCount()), item.attemptCount());
        return recordResult.execute(command,
                new IdempotencyStore.Key("PUT", resultPath(run.id(), item.id()), UUID.randomUUID())).current();
    }

    private static void assertValidation(ResultActions actions) throws Exception {
        actions.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    private JsonNode body(ResultActions actions) throws Exception {
        return json.readTree(actions.andReturn().getResponse().getContentAsByteArray());
    }

    private static UUID id(JsonNode body) {
        return UUID.fromString(body.path("id").asString());
    }

    private <T> void inLockOrder(Supplier<?> first, Supplier<T> second, Consumer<T> verify) throws Exception {
        withHeldTransaction(first, second, future -> {
            try {
                verify.accept(future.get(10, TimeUnit.SECONDS));
            } catch (Exception error) {
                throw new AssertionError("Expected a successful second transaction.", error);
            }
        });
    }

    private void inLockOrderExpectingConflict(Supplier<?> first, Supplier<?> second, DomainException.Code code) throws Exception {
        withHeldTransaction(first, second, future -> assertThatThrownBy(() -> future.get(10, TimeUnit.SECONDS))
                .isInstanceOfSatisfying(ExecutionException.class, failure ->
                        assertThat(failure.getCause()).isInstanceOfSatisfying(DomainException.class, error ->
                                assertThat(error.code()).isEqualTo(code))));
    }

    private <T> void withHeldTransaction(Supplier<?> first, Supplier<T> second, Consumer<Future<T>> verify) throws Exception {
        CountDownLatch firstWrote = new CountDownLatch(1);
        CountDownLatch competitorStarted = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<?> firstResult = executor.submit(() -> transactions.execute(status -> {
                Object result = first.get();
                firstWrote.countDown();
                await(competitorStarted);
                return result;
            }));
            await(firstWrote);
            Future<T> secondResult = executor.submit(() -> {
                competitorStarted.countDown();
                return second.get();
            });
            firstResult.get(10, TimeUnit.SECONDS);
            verify.accept(secondResult);
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            assertThat(latch.await(10, TimeUnit.SECONDS)).isTrue();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while coordinating transactions.", error);
        }
    }
}
