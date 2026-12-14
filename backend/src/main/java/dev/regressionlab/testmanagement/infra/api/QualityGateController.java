package dev.regressionlab.testmanagement.infra.api;

import dev.regressionlab.testmanagement.application.usecase.qualitygate.GetQualityGateUseCase;
import dev.regressionlab.testmanagement.application.usecase.qualitygate.UpdateQualityGatePolicyUseCase;
import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGateEvaluation;
import dev.regressionlab.testmanagement.domain.entity.qualitygate.QualityGatePolicy;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
class QualityGateController {
    record Input(@NotNull Integer minPassPercent, @NotNull Integer maxBlocked,
                 @NotNull Integer maxRegressions, @NotNull Boolean requireBaseline) {}

    private final GetQualityGateUseCase get;
    private final UpdateQualityGatePolicyUseCase update;

    QualityGateController(GetQualityGateUseCase get, UpdateQualityGatePolicyUseCase update) {
        this.get = get;
        this.update = update;
    }

    @GetMapping("/test-runs/{runId}/quality-gate")
    QualityGateEvaluation report(@PathVariable String runId) {
        return get.execute(RequestValues.uuid(runId, "runId"));
    }

    @GetMapping("/quality-gate-policy")
    ResponseEntity<QualityGatePolicy> current() {
        return response(get.policy());
    }

    @PutMapping("/quality-gate-policy")
    ResponseEntity<QualityGatePolicy> replace(@RequestHeader HttpHeaders headers, @Valid @RequestBody Input input) {
        var policy = new QualityGatePolicy(revision(headers), input.minPassPercent(), input.maxBlocked(),
                input.maxRegressions(), input.requireBaseline());
        return response(update.execute(policy));
    }

    private static long revision(HttpHeaders headers) {
        var tags = headers.get(HttpHeaders.IF_MATCH);
        if (tags == null) throw new ApiInputException(428, "PRECONDITION_REQUIRED", "Send If-Match.");
        if (tags.size() != 1 || !tags.getFirst().matches("\"policy-[1-9][0-9]{0,17}\"")) {
            throw new ApiInputException(400, "INVALID_PRECONDITION", "Expected a single policy tag.");
        }
        String value = tags.getFirst();
        return Long.parseLong(value.substring(8, value.length() - 1));
    }

    private static ResponseEntity<QualityGatePolicy> response(QualityGatePolicy policy) {
        return ResponseEntity.ok().eTag("\"policy-" + policy.revision() + "\"").body(policy);
    }
}
