package dev.regressionlab.testmanagement.infra.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class UpgradeFromV1IT {
    private static final String CASE = "/api/v1/test-cases/91111111-1111-4111-8111-111111111111";
    private static final String OPEN = "/api/v1/test-runs/93333333-3333-4333-8333-333333333333";
    private static final String CLOSED = "/api/v1/test-runs/94444444-4444-4444-8444-444444444444";

    @Container
    private static final PostgreSQLContainer DATABASE = new PostgreSQLContainer("postgres:18.7-alpine");

    @DynamicPropertySource
    static void installPreviousVersion(DynamicPropertyRegistry registry) {
        var source = new DriverManagerDataSource(DATABASE.getJdbcUrl(), DATABASE.getUsername(), DATABASE.getPassword());
        Flyway.configure().dataSource(source).target("1").load().migrate();
        new ResourceDatabasePopulator(new ClassPathResource("upgrade/v1-data.sql")).execute(source);
        registry.add("spring.datasource.url", DATABASE::getJdbcUrl);
        registry.add("spring.datasource.username", DATABASE::getUsername);
        registry.add("spring.datasource.password", DATABASE::getPassword);
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void importsLatestResultsWithOriginalDates() throws Exception {
        var contract = new OpenApiAssertions();
        mvc.perform(get(OPEN)).andDo(contract).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].status").value("PENDING"))
                .andExpect(jsonPath("$.items[0].attemptCount").value(0))
                .andExpect(jsonPath("$.items[1].status").value("BLOCKED"))
                .andExpect(jsonPath("$.items[1].attemptCount").value(1));
        mvc.perform(get(OPEN + "/items/95555555-5555-4555-8555-555555555555/attempts")).andDo(contract)
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get(CLOSED)).andDo(contract).andExpect(status().isOk())
                .andExpect(jsonPath("$.closedAt").value("2026-01-15T13:00:00Z"))
                .andExpect(jsonPath("$.items[0].title").value("Legacy" + (char) 7 + " case"))
                .andExpect(jsonPath("$.summary.passed").value(1)).andExpect(jsonPath("$.summary.failed").value(1));
        mvc.perform(get(CLOSED + "/items/97777777-7777-4777-8777-777777777777/attempts")).andDo(contract)
                .andExpect(jsonPath("$.items[0].number").value(1))
                .andExpect(jsonPath("$.items[0].origin").value("MIGRATED"))
                .andExpect(jsonPath("$.items[0].recordedAt").value("2026-01-15T12:45:00Z"))
                .andExpect(jsonPath("$.items[0].note").value("Original failure"))
                .andExpect(jsonPath("$.items[0].defectUrl").value((Object) null));
        mvc.perform(put(CLOSED + "/items/97777777-7777-4777-8777-777777777777/result")
                        .header("If-Match", WriteHeaders.resultTag(UUID.fromString("97777777-7777-4777-8777-777777777777"), 1))
                        .header(WriteHeaders.IDEMPOTENCY_KEY, UUID.randomUUID())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"PASSED\"}"))
                .andDo(contract).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TEST_RUN_CLOSED"));
        assertThat(jdbc.queryForObject("select count(*) from test_run_attempts", Long.class)).isEqualTo(3);
    }

    @Test
    void keepsPreviouslyStoredTextAndValidatesNewEdits() throws Exception {
        var contract = new OpenApiAssertions();
        String revision = WriteHeaders.caseTag(UUID.fromString("91111111-1111-4111-8111-111111111111"), 1);
        mvc.perform(get(CASE)).andDo(contract).andExpect(status().isOk())
                .andExpect(header().string("ETag", revision))
                .andExpect(jsonPath("$.title").value("Legacy" + (char) 7 + " case"));
        mvc.perform(put(CASE).header("If-Match", revision).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Legacy\\u0007 case\",\"steps\":[\"Step\"],\"expectedResult\":\"Okay\"}"))
                .andDo(contract).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fieldErrors[0].field").value("title"));
    }
}
