package dev.regressionlab.testmanagement.infra.api.controller.testrun;

import dev.regressionlab.testmanagement.application.port.IdempotencyStore;
import dev.regressionlab.testmanagement.application.usecase.testrun.CloseTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.CompareTestRunsUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.GetTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.ListTestRunAttemptsUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.ListTestRunsUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.OpenTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.RecordTestResultUseCase;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import dev.regressionlab.testmanagement.infra.api.PageResponse;
import dev.regressionlab.testmanagement.infra.api.RequestValues;
import dev.regressionlab.testmanagement.infra.api.WriteHeaders;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(TestRunController.PATH)
class TestRunController {
    static final String PATH = "/api/v1/test-runs";
    private final ListTestRunsUseCase list;
    private final GetTestRunUseCase get;
    private final OpenTestRunUseCase open;
    private final RecordTestResultUseCase record;
    private final ListTestRunAttemptsUseCase attempts;
    private final CloseTestRunUseCase close;
    private final CompareTestRunsUseCase compare;

    TestRunController(ListTestRunsUseCase list, GetTestRunUseCase get, OpenTestRunUseCase open,
                      RecordTestResultUseCase record, CloseTestRunUseCase close, ListTestRunAttemptsUseCase attempts,
                      CompareTestRunsUseCase compare) {
        this.list = list;
        this.get = get;
        this.open = open;
        this.record = record;
        this.close = close;
        this.attempts = attempts;
        this.compare = compare;
    }

    @GetMapping
    PageResponse<TestRunListItemResponse> list(@RequestParam(required = false) String status,
                                               @RequestParam(required = false) String q,
                                               @RequestParam(required = false) String page,
                                               @RequestParam(required = false) String size) {
        TestRunStatus filter = status == null ? null : RequestValues.enumeration(status, TestRunStatus.class, "status");
        return PageResponse.from(list.execute(filter, q, RequestValues.page(page, size)), TestRunListItemResponse::from);
    }

    @GetMapping("/{runId}")
    TestRunResponse get(@PathVariable String runId) {
        return TestRunResponse.from(get.execute(RequestValues.uuid(runId, "runId")));
    }

    @GetMapping("/{runId}/comparison")
    TestRunComparisonResponse compare(@PathVariable String runId, @RequestParam(required = false) String baselineId) {
        return TestRunComparisonResponse.from(compare.execute(RequestValues.uuid(baselineId, "baselineId"),
                RequestValues.uuid(runId, "runId")));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<TestRunResponse> open(@RequestHeader HttpHeaders headers, @Valid @RequestBody OpenTestRunRequest request) {
        var key = new IdempotencyStore.Key("POST", PATH, WriteHeaders.idempotencyKey(headers));
        var write = open.execute(request.toCommand(), key);
        TestRunResponse result = TestRunResponse.from(write.current());
        return ResponseEntity.created(URI.create(PATH + "/" + result.id()))
                .header(WriteHeaders.IDEMPOTENCY_REPLAYED, Boolean.toString(write.replayed())).body(result);
    }

    @PutMapping(path = "/{runId}/items/{itemId}/result", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<TestRunResponse> record(@PathVariable String runId, @PathVariable String itemId,
                                           @RequestHeader HttpHeaders headers,
                                           @Valid @RequestBody RecordTestResultRequest request) {
        var run = RequestValues.uuid(runId, "runId");
        var item = RequestValues.uuid(itemId, "itemId");
        var revision = WriteHeaders.resultRevision(headers, item);
        var key = new IdempotencyStore.Key("PUT", PATH + "/" + run + "/items/" + item + "/result",
                WriteHeaders.idempotencyKey(headers));
        var write = record.execute(request.toCommand(run, item, revision), key);
        return ResponseEntity.ok().header(WriteHeaders.IDEMPOTENCY_REPLAYED, Boolean.toString(write.replayed()))
                .body(TestRunResponse.from(write.current()));
    }

    @GetMapping("/{runId}/items/{itemId}/attempts")
    PageResponse<TestRunAttemptResponse> attempts(@PathVariable String runId, @PathVariable String itemId,
                                                   @RequestParam(required = false) String page,
                                                   @RequestParam(required = false) String size) {
        return PageResponse.from(attempts.execute(RequestValues.uuid(runId, "runId"), RequestValues.uuid(itemId, "itemId"),
                RequestValues.page(page, size)), TestRunAttemptResponse::from);
    }

    @PostMapping("/{runId}/close")
    TestRunResponse close(@PathVariable String runId) {
        return TestRunResponse.from(close.execute(RequestValues.uuid(runId, "runId")));
    }
}
