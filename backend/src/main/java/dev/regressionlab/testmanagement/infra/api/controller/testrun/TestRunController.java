package dev.regressionlab.testmanagement.infra.api.controller.testrun;

import dev.regressionlab.testmanagement.application.usecase.testrun.CloseTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.GetTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.ListTestRunsUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.OpenTestRunUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrun.RecordTestResultUseCase;
import dev.regressionlab.testmanagement.domain.entity.testrun.TestRunStatus;
import dev.regressionlab.testmanagement.infra.api.PageResponse;
import dev.regressionlab.testmanagement.infra.api.RequestValues;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
    private final CloseTestRunUseCase close;

    TestRunController(ListTestRunsUseCase list, GetTestRunUseCase get, OpenTestRunUseCase open,
                      RecordTestResultUseCase record, CloseTestRunUseCase close) {
        this.list = list;
        this.get = get;
        this.open = open;
        this.record = record;
        this.close = close;
    }

    @GetMapping
    PageResponse<TestRunListItemResponse> list(@RequestParam(required = false) String status,
                                               @RequestParam(required = false) String page,
                                               @RequestParam(required = false) String size) {
        TestRunStatus filter = status == null ? null : RequestValues.enumeration(status, TestRunStatus.class, "status");
        return PageResponse.from(list.execute(filter, RequestValues.page(page, size)), TestRunListItemResponse::from);
    }

    @GetMapping("/{runId}")
    TestRunResponse get(@PathVariable String runId) {
        return TestRunResponse.from(get.execute(RequestValues.uuid(runId, "runId")));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<TestRunResponse> open(@Valid @RequestBody OpenTestRunRequest request) {
        TestRunResponse result = TestRunResponse.from(open.execute(request.toCommand()));
        return ResponseEntity.created(URI.create(PATH + "/" + result.id())).body(result);
    }

    @PutMapping(path = "/{runId}/items/{itemId}/result", consumes = MediaType.APPLICATION_JSON_VALUE)
    TestRunResponse record(@PathVariable String runId, @PathVariable String itemId,
                           @Valid @RequestBody RecordTestResultRequest request) {
        return TestRunResponse.from(record.execute(
                request.toCommand(RequestValues.uuid(runId, "runId"), RequestValues.uuid(itemId, "itemId"))));
    }

    @PostMapping("/{runId}/close")
    TestRunResponse close(@PathVariable String runId) {
        return TestRunResponse.from(close.execute(RequestValues.uuid(runId, "runId")));
    }
}
