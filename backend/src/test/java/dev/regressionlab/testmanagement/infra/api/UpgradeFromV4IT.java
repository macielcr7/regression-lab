package dev.regressionlab.testmanagement.infra.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.regressionlab.testmanagement.application.RequestFingerprint;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.ProcessTestRunImportUseCase;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.ImportEvent;
import java.time.Instant;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class UpgradeFromV4IT {
    private static final String CASE_ID = "81111111-8111-4111-8111-111111111111";
    private static final String RUN_ID = "83333333-8333-4333-8333-333333333333";
    private static final String MANUAL_ITEM_ID = "85555555-8555-4555-8555-555555555555";
    private static final String CASE = "/api/v1/test-cases/" + CASE_ID;
    private static final String RUN = "/api/v1/test-runs/" + RUN_ID;
    private static final UUID LEGACY_RESULT_KEY = UUID.fromString("8a111111-1111-4111-8111-111111111111");
    private static final String LEGACY_RESULT_FINGERPRINT = "a12dab99f0fb71d68afcfcae9cc38e79e7e1061246f52bb67b06a08aad57742d";
    private static final String JUNIT_REPORT = """
            <?xml version="1.0" encoding="UTF-8"?>
            <testsuite name="upgraded-v4" tests="1" failures="0">
              <testcase classname="CheckoutTest" name="legacyV4Test"/>
            </testsuite>
            """;

    @Container
    private static final PostgreSQLContainer DATABASE = new PostgreSQLContainer("postgres:18.7-alpine");

    @DynamicPropertySource
    static void upgradeV4Database(DynamicPropertyRegistry registry) {
        var source = new DriverManagerDataSource(DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword());
        Flyway.configure().dataSource(source).target("4").load().migrate();
        new ResourceDatabasePopulator(new ClassPathResource("upgrade/v4-data.sql")).execute(source);
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private ProcessTestRunImportUseCase processImport;

    @Test
    void upgradesV4DataAndReplaysTheOriginalManualResultFingerprint() throws Exception {
        var contract = new OpenApiAssertions();
        String originalTag = WriteHeaders.resultTag(UUID.fromString(MANUAL_ITEM_ID), 0);

        assertThat(RequestFingerprint.of(originalTag, "FAILED", "V4 failure", null))
                .isEqualTo(LEGACY_RESULT_FINGERPRINT);
        mvc.perform(get(RUN)).andDo(contract).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.items[0].title").value("V4 manual case"))
                .andExpect(jsonPath("$.items[0].automationRef").doesNotExist())
                .andExpect(jsonPath("$.items[1].status").value("PENDING"))
                .andExpect(jsonPath("$.items[1].attemptCount").value(0));

        mvc.perform(get(RUN + "/items/" + MANUAL_ITEM_ID + "/attempts")).andDo(contract)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].origin").value("RECORDED"))
                .andExpect(jsonPath("$.items[0].importId").doesNotExist())
                .andExpect(jsonPath("$.items[0].note").value("V4 failure"));

        mvc.perform(put(RUN + "/items/" + MANUAL_ITEM_ID + "/result")
                        .header("If-Match", originalTag)
                        .header(WriteHeaders.IDEMPOTENCY_KEY, LEGACY_RESULT_KEY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"FAILED\",\"note\":\"V4 failure\"}"))
                .andDo(contract).andExpect(status().isOk())
                .andExpect(header().string(WriteHeaders.IDEMPOTENCY_REPLAYED, "true"))
                .andExpect(jsonPath("$.items[0].attemptCount").value(1))
                .andExpect(jsonPath("$.items[0].note").value("V4 failure"));
        assertThat(jdbc.queryForObject("select count(*) from test_run_attempts where run_item_id = ?",
                Long.class, UUID.fromString(MANUAL_ITEM_ID))).isEqualTo(1);
    }

    @Test
    void preservesOrClearsCatalogReferenceAndImportsAgainstTheUpgradedRunSnapshot() throws Exception {
        var contract = new OpenApiAssertions();
        UUID caseId = UUID.fromString(CASE_ID);
        String revisionOne = WriteHeaders.caseTag(caseId, 1);
        mvc.perform(get(CASE)).andDo(contract).andExpect(status().isOk())
                .andExpect(jsonPath("$.automationRef").doesNotExist());

        String linkedCase = """
                {"title":"V4 manual case","steps":["Old step"],"expectedResult":"Old expectation",
                 "automationRef":{"className":" CheckoutTest ","testName":" legacyV4Test "}}
                """;
        mvc.perform(put(CASE).header("If-Match", revisionOne).contentType(MediaType.APPLICATION_JSON).content(linkedCase))
                .andDo(contract).andExpect(status().isOk())
                .andExpect(header().string("ETag", WriteHeaders.caseTag(caseId, 2)))
                .andExpect(jsonPath("$.automationRef.className").value("CheckoutTest"))
                .andExpect(jsonPath("$.automationRef.testName").value("legacyV4Test"));

        String withoutReference = """
                {"title":"V4 manual case","steps":["Old step"],"expectedResult":"Old expectation"}
                """;
        mvc.perform(put(CASE).header("If-Match", WriteHeaders.caseTag(caseId, 2))
                        .contentType(MediaType.APPLICATION_JSON).content(withoutReference))
                .andDo(contract).andExpect(status().isOk())
                .andExpect(header().string("ETag", WriteHeaders.caseTag(caseId, 2)))
                .andExpect(jsonPath("$.automationRef.testName").value("legacyV4Test"));

        mvc.perform(put(CASE).header("If-Match", WriteHeaders.caseTag(caseId, 2)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"V4 manual case","steps":["Old step"],"expectedResult":"Old expectation",
                                 "automationRef":null}
                                """))
                .andDo(contract).andExpect(status().isOk())
                .andExpect(header().string("ETag", WriteHeaders.caseTag(caseId, 3)))
                .andExpect(jsonPath("$.automationRef").doesNotExist());

        mvc.perform(put(CASE).header("If-Match", WriteHeaders.caseTag(caseId, 3)).contentType(MediaType.APPLICATION_JSON)
                        .content(linkedCase))
                .andDo(contract).andExpect(status().isOk())
                .andExpect(header().string("ETag", WriteHeaders.caseTag(caseId, 4)));

        MvcResult opened = mvc.perform(post("/api/v1/test-runs")
                        .header(WriteHeaders.IDEMPOTENCY_KEY, UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":\"v4-upgrade\",\"caseIds\":[\"" + CASE_ID + "\"]}"))
                .andDo(contract).andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[0].automationRef.className").value("CheckoutTest"))
                .andExpect(jsonPath("$.items[0].automationRef.testName").value("legacyV4Test"))
                .andReturn();
        UUID newRunId = UUID.fromString(JsonMapper.builder().build()
                .readTree(opened.getResponse().getContentAsByteArray()).path("id").asString());
        UUID newItemId = jdbc.queryForObject("select id from test_run_items where run_id = ?", UUID.class, newRunId);

        mvc.perform(put(CASE).header("If-Match", WriteHeaders.caseTag(caseId, 4)).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"V4 manual case","steps":["Old step"],"expectedResult":"Old expectation",
                                 "automationRef":null}
                                """))
                .andDo(contract).andExpect(status().isOk())
                .andExpect(header().string("ETag", WriteHeaders.caseTag(caseId, 5)))
                .andExpect(jsonPath("$.automationRef").doesNotExist());
        mvc.perform(get("/api/v1/test-runs/" + newRunId)).andDo(contract).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].automationRef.testName").value("legacyV4Test"));
        mvc.perform(get(RUN)).andDo(contract).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].automationRef").doesNotExist());

        MvcResult accepted = mvc.perform(multipart("/api/v1/test-runs/" + newRunId + "/imports")
                        .file(new MockMultipartFile("file", "v4-upgrade.xml", "application/xml",
                                JUNIT_REPORT.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                        .header(WriteHeaders.IDEMPOTENCY_KEY, UUID.randomUUID()))
                .andDo(contract).andExpect(status().isAccepted()).andReturn();
        String location = accepted.getResponse().getHeader("Location");
        UUID importId = UUID.fromString(location.substring(location.lastIndexOf('/') + 1));
        UUID eventId = jdbc.queryForObject("select processing_event_id from test_run_imports where id = ?",
                UUID.class, importId);
        processImport.execute(new ImportEvent(eventId, importId, 1, ImportEvent.Type.PROCESS, Instant.now(), null));

        mvc.perform(get("/api/v1/test-runs/" + newRunId + "/imports/" + importId)).andDo(contract)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.totals.applied").value(1));
        mvc.perform(get("/api/v1/test-runs/" + newRunId + "/imports/" + importId + "/entries")).andDo(contract)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].disposition").value("APPLIED"))
                .andExpect(jsonPath("$.items[0].itemId").value(newItemId.toString()));
        mvc.perform(get("/api/v1/test-runs/" + newRunId + "/items/" + newItemId + "/attempts")).andDo(contract)
                .andExpect(status().isOk()).andExpect(jsonPath("$.items[0].origin").value("IMPORTED"))
                .andExpect(jsonPath("$.items[0].importId").value(importId.toString()));
        assertThat(jdbc.queryForObject("select automation_class_name from test_run_items where id = ?",
                String.class, newItemId)).isEqualTo("CheckoutTest");
        assertThat(jdbc.queryForObject("select automation_test_name from test_run_items where id = ?",
                String.class, newItemId)).isEqualTo("legacyV4Test");
    }
}
