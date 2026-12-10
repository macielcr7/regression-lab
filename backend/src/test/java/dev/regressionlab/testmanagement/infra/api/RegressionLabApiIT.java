package dev.regressionlab.testmanagement.infra.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.regressionlab.testmanagement.application.ApplicationException;
import dev.regressionlab.testmanagement.application.usecase.testcase.ArchiveTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.CloseTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.OpenTestRunCommand;
import dev.regressionlab.testmanagement.application.usecase.testrun.OpenTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.RecordTestResultCommand;
import dev.regressionlab.testmanagement.application.usecase.testrun.RecordTestResultUseCase;
import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.entity.testrun.ExecutionStatus;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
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

    @BeforeEach
    void clearTables() {
        jdbc.execute("truncate test_run_items, test_runs, test_cases");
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
        mvc.perform(post(CASES + "/" + archived + "/archive")).andExpect(status().isOk());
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
        UUID oldRun = id(body(open("v1", List.of(caseId)).andExpect(status().isCreated())));
        mvc.perform(put(CASES + "/" + caseId).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(caseContent("Edited"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(caseId.toString()));
        UUID newRun = id(body(open("v2", List.of(caseId)).andExpect(status().isCreated())));
        JsonNode archived = body(mvc.perform(post(CASES + "/" + caseId + "/archive")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ARCHIVED")));
        mvc.perform(post(CASES + "/" + caseId + "/archive")).andExpect(status().isOk())
                .andExpect(jsonPath("$.updatedAt").value(archived.path("updatedAt").asString()));
        mvc.perform(get(CASES)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(CASES).param("status", "ARCHIVED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].id").value(caseId.toString()));
        mvc.perform(get(CASES + "/" + caseId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Edited"));
        mvc.perform(get(RUNS + "/" + oldRun)).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].title").value("Original"));
        mvc.perform(get(RUNS + "/" + newRun)).andExpect(status().isOk()).andExpect(jsonPath("$.items[0].title").value("Edited"));
        mvc.perform(put(CASES + "/" + caseId).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(caseContent("Retry"))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TEST_CASE_ARCHIVED"));
    }

    @Test
    void validatesTextTypesFieldsAndPagination() throws Exception {
        assertValidation(mvc.perform(post(CASES).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":123,\"steps\":[\"Step\"],\"expectedResult\":\"Okay\"}")));
        assertValidation(mvc.perform(post(CASES).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Case\",\"steps\":[false],\"expectedResult\":\"Okay\"}")));
        assertValidation(mvc.perform(post(CASES).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"\",\"steps\":[\"Step\"],\"expectedResult\":\"Okay\"}")));
        assertValidation(mvc.perform(post(CASES).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Case\",\"steps\":[],\"expectedResult\":\"Okay\"}")));
        assertValidation(mvc.perform(post(CASES).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Case\",\"steps\":[\"Step\"],\"expectedResult\":\" \"}")));
        mvc.perform(post(CASES).contentType(MediaType.TEXT_PLAIN).content("plain"))
                .andExpect(status().isUnsupportedMediaType()).andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
        assertValidation(mvc.perform(get(CASES).param("page", "100001")));
        assertValidation(mvc.perform(get(CASES).param("size", "51")));
        assertValidation(mvc.perform(get(CASES).param("status", "PENDING")));
        assertValidation(mvc.perform(get(CASES + "/bad-id")));
        mvc.perform(get(CASES + "/" + UNKNOWN)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEST_CASE_NOT_FOUND"));
        mvc.perform(put(CASES + "/" + UNKNOWN).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(caseContent("Missing"))))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("TEST_CASE_NOT_FOUND"));
        mvc.perform(post(CASES + "/" + UNKNOWN + "/archive")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TEST_CASE_NOT_FOUND"));
    }

    @Test
    void recordsCorrectsClosesAndFindsHistory() throws Exception {
        JsonNode run = body(open("v1", List.of(createCase("Case"))).andExpect(status().isCreated()));
        UUID runId = id(run);
        UUID itemId = id(run.path("items").get(0));
        mvc.perform(post(RUNS + "/" + runId + "/close")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TEST_RUN_PENDING_ITEMS"));
        for (String result : List.of("FAILED", "BLOCKED")) {
            record(runId, itemId, result, " ").andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.code").value("RESULT_NOTE_REQUIRED"));
        }
        assertValidation(record(runId, itemId, "PENDING", ""));
        assertValidation(record(runId, itemId, "PASSED", "x".repeat(1001)));
        record(runId, itemId, "FAILED", "Low discount").andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.failed").value(1));
        JsonNode corrected = body(record(runId, itemId, "BLOCKED", " Waiting ")
                .andExpect(status().isOk()).andExpect(jsonPath("$.summary.failed").value(0))
                .andExpect(jsonPath("$.summary.blocked").value(1))
                .andExpect(jsonPath("$.items[0].note").value("Waiting")));
        record(runId, itemId, "BLOCKED", "Waiting").andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].recordedAt").value(corrected.path("items").get(0).path("recordedAt").asString()));

        JsonNode closed = body(mvc.perform(post(RUNS + "/" + runId + "/close")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED")).andExpect(jsonPath("$.summary.pending").value(0)));
        mvc.perform(post(RUNS + "/" + runId + "/close")).andExpect(status().isOk())
                .andExpect(jsonPath("$.closedAt").value(closed.path("closedAt").asString()));
        record(runId, itemId, "PASSED", "").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TEST_RUN_CLOSED"));
        mvc.perform(get(RUNS).param("status", "CLOSED")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].summary.blocked").value(1));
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
    }

    @Test
    void serializesResultAndCloseInEitherLockOrder() throws Exception {
        UUID firstCase = createCase("Case");
        var first = openRun.execute(new OpenTestRunCommand("v1", List.of(firstCase)));
        var passFirst = new RecordTestResultCommand(first.id(), first.items().getFirst().id(), ExecutionStatus.PASSED, null);
        inLockOrder(() -> recordResult.execute(passFirst), () -> closeRun.execute(first.id()),
                reply -> assertThat(reply.status()).isEqualTo(TestRunStatus.CLOSED));

        var second = openRun.execute(new OpenTestRunCommand("v2", List.of(firstCase)));
        var passSecond = new RecordTestResultCommand(second.id(), second.items().getFirst().id(), ExecutionStatus.PASSED, null);
        recordResult.execute(passSecond);
        var changeSecond = new RecordTestResultCommand(second.id(), second.items().getFirst().id(), ExecutionStatus.FAILED, "Late");
        inLockOrderExpectingConflict(() -> closeRun.execute(second.id()), () -> recordResult.execute(changeSecond),
                DomainException.Code.TEST_RUN_CLOSED);
        mvc.perform(get(RUNS + "/" + second.id())).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].status").value("PASSED"));
    }

    @Test
    void openingAfterAnArchiveWaitsAndRejectsTheUnavailableCase() throws Exception {
        UUID caseId = createCase("Case");
        withHeldTransaction(() -> archiveCase.execute(caseId), () -> openRun.execute(new OpenTestRunCommand("v1", List.of(caseId))),
                future -> assertThatThrownBy(() -> future.get(10, TimeUnit.SECONDS))
                        .isInstanceOfSatisfying(ExecutionException.class, failure -> {
                            assertThat(failure.getCause()).isInstanceOfSatisfying(ApplicationException.class, error -> {
                                assertThat(error.code()).isEqualTo(ApplicationException.Code.TEST_CASE_UNAVAILABLE);
                                assertThat(error.unavailableCaseIds()).containsExactly(caseId);
                            });
                        }));
        mvc.perform(get(RUNS)).andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
    }

    private UUID createCase(String title) throws Exception {
        var response = mvc.perform(post(CASES).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(caseContent(title))))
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
        return mvc.perform(post(RUNS).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("version", version, "caseIds", ids))));
    }

    private ResultActions record(UUID runId, UUID itemId, String result, String note) throws Exception {
        return mvc.perform(put(RUNS + "/" + runId + "/items/" + itemId + "/result").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("status", result, "note", note))));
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
