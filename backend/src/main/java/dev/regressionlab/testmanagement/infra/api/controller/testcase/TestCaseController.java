package dev.regressionlab.testmanagement.infra.api.controller.testcase;

import dev.regressionlab.testmanagement.application.usecase.testcase.ArchiveTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.CreateTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.GetTestCaseUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.ListTestCasesUseCase;
import dev.regressionlab.testmanagement.application.usecase.testcase.UpdateTestCaseUseCase;
import dev.regressionlab.testmanagement.domain.entity.testcase.TestCaseStatus;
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
                                        @RequestParam(required = false) String page,
                                        @RequestParam(required = false) String size) {
        TestCaseStatus filter = status == null ? TestCaseStatus.ACTIVE
                : RequestValues.enumeration(status, TestCaseStatus.class, "status");
        return PageResponse.from(list.execute(filter, RequestValues.page(page, size)), TestCaseResponse::from);
    }

    @GetMapping("/{caseId}")
    TestCaseResponse get(@PathVariable String caseId) {
        return TestCaseResponse.from(get.execute(RequestValues.uuid(caseId, "caseId")));
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<TestCaseResponse> create(@Valid @RequestBody SaveTestCaseRequest request) {
        TestCaseResponse result = TestCaseResponse.from(create.execute(request.toContent()));
        return ResponseEntity.created(URI.create(PATH + "/" + result.id())).body(result);
    }

    @PutMapping(path = "/{caseId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    TestCaseResponse update(@PathVariable String caseId, @Valid @RequestBody SaveTestCaseRequest request) {
        return TestCaseResponse.from(update.execute(RequestValues.uuid(caseId, "caseId"), request.toContent()));
    }

    @PostMapping("/{caseId}/archive")
    TestCaseResponse archive(@PathVariable String caseId) {
        return TestCaseResponse.from(archive.execute(RequestValues.uuid(caseId, "caseId")));
    }
}
