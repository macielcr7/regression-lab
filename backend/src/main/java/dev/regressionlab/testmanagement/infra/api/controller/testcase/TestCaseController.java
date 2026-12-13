package dev.regressionlab.testmanagement.infra.api.controller.testcase;

import dev.regressionlab.testmanagement.application.port.IdempotencyStore;
import dev.regressionlab.testmanagement.application.usecase.testcase.ArchiveTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.CreateTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.GetTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.ListTestCasesUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.UpdateTestCaseUseCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseStatus;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCase;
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
@RequestMapping(TestCaseController.PATH)
class TestCaseController {
    static final String PATH = "/api/v1/test-cases";
    private final ListTestCasesUseCase list;
    private final GetTestCaseUseCase get;
    private final CreateTestCaseUseCase create;
    private final UpdateTestCaseUseCase update;
    private final ArchiveTestCaseUseCase archive;

    TestCaseController(ListTestCasesUseCase list, GetTestCaseUseCase get, CreateTestCaseUseCase create,
                       UpdateTestCaseUseCase update, ArchiveTestCaseUseCase archive) {
        this.list = list;
        this.get = get;
        this.create = create;
        this.update = update;
        this.archive = archive;
    }

    @GetMapping
    PageResponse<TestCaseResponse> list(@RequestParam(required = false) String status,
                                        @RequestParam(required = false) String q,
                                        @RequestParam(required = false) String page,
                                        @RequestParam(required = false) String size) {
        TestCaseStatus filter = status == null ? TestCaseStatus.ACTIVE
                : RequestValues.enumeration(status, TestCaseStatus.class, "status");
        return PageResponse.from(list.execute(filter, q, RequestValues.page(page, size)), TestCaseResponse::from);
    }

    @GetMapping("/{caseId}")
    ResponseEntity<TestCaseResponse> get(@PathVariable String caseId) {
        return detail(get.execute(RequestValues.uuid(caseId, "caseId")));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<TestCaseResponse> create(@RequestHeader HttpHeaders headers, @Valid @RequestBody SaveTestCaseRequest request) {
        var key = new IdempotencyStore.Key("POST", PATH, WriteHeaders.idempotencyKey(headers));
        var write = create.execute(request.toContent(), key);
        TestCase result = write.current();
        return ResponseEntity.created(URI.create(PATH + "/" + result.id()))
                .eTag(WriteHeaders.caseTag(result.id(), result.revision()))
                .header(WriteHeaders.IDEMPOTENCY_REPLAYED, Boolean.toString(write.replayed()))
                .body(TestCaseResponse.from(result));
    }

    @PutMapping(path = "/{caseId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<TestCaseResponse> update(@PathVariable String caseId, @RequestHeader HttpHeaders headers,
                                            @Valid @RequestBody SaveTestCaseRequest request) {
        var id = RequestValues.uuid(caseId, "caseId");
        return detail(update.execute(id, request.toContent(), request.automationRefProvided(),
                WriteHeaders.caseRevision(headers, id)));
    }

    @PostMapping("/{caseId}/archive")
    ResponseEntity<TestCaseResponse> archive(@PathVariable String caseId, @RequestHeader HttpHeaders headers) {
        var id = RequestValues.uuid(caseId, "caseId");
        return detail(archive.execute(id, WriteHeaders.caseRevision(headers, id)));
    }

    private ResponseEntity<TestCaseResponse> detail(TestCase testCase) {
        return ResponseEntity.ok().eTag(WriteHeaders.caseTag(testCase.id(), testCase.revision()))
                .body(TestCaseResponse.from(testCase));
    }
}
