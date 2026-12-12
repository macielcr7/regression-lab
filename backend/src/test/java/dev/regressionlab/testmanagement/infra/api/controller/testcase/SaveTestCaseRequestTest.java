package dev.regressionlab.testmanagement.infra.api.controller.testcase;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class SaveTestCaseRequestTest {
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void distinguishesOmittedAutomationReferenceFromExplicitNull() throws Exception {
        String fields = "\"title\":\"Case\",\"steps\":[\"Step\"],\"expectedResult\":\"Okay\"";
        SaveTestCaseRequest omitted = json.readValue("{" + fields + "}", SaveTestCaseRequest.class);
        SaveTestCaseRequest explicitNull = json.readValue("{" + fields + ",\"automationRef\":null}",
                SaveTestCaseRequest.class);
        SaveTestCaseRequest specified = json.readValue("{" + fields
                + ",\"automationRef\":{\"className\":\" CheckoutTest \",\"testName\":\"appliesValidCoupon\"}}",
                SaveTestCaseRequest.class);

        assertThat(omitted.automationRefProvided()).isFalse();
        assertThat(explicitNull.automationRefProvided()).isTrue();
        assertThat(specified.automationRefProvided()).isTrue();
        assertThat(specified.toContent().automationRef().className()).isEqualTo("CheckoutTest");
    }
}
