package dev.regressionlab.testmanagement.infra.api.controller.testrunimport;

import dev.regressionlab.testmanagement.application.port.IdempotencyStore;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.GetTestRunImportUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.ListTestRunImportEntriesUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.ListTestRunImportsUseCase;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.SubmitTestRunImportCommand;
import dev.regressionlab.testmanagement.application.usecase.testrunimport.SubmitTestRunImportUseCase;
import dev.regressionlab.testmanagement.domain.DomainException;
import dev.regressionlab.testmanagement.domain.entity.testrunimport.TestRunImportEntry;
import dev.regressionlab.testmanagement.infra.api.PageResponse;
import dev.regressionlab.testmanagement.infra.api.RequestValues;
import dev.regressionlab.testmanagement.infra.api.WriteHeaders;
import dev.regressionlab.testmanagement.infra.telemetry.ImportTracing;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

@RestController
@RequestMapping("/api/v1/test-runs/{runId}/imports")
class TestRunImportController {
    private static final List<MediaType> FILE_MEDIA = List.of(
            MediaType.APPLICATION_XML, MediaType.TEXT_XML, MediaType.APPLICATION_OCTET_STREAM);

    private final SubmitTestRunImportUseCase submit;
    private final ListTestRunImportsUseCase list;
    private final GetTestRunImportUseCase detail;
    private final ListTestRunImportEntriesUseCase entries;

    TestRunImportController(SubmitTestRunImportUseCase submit, ListTestRunImportsUseCase list,
                            GetTestRunImportUseCase detail, ListTestRunImportEntriesUseCase entries) {
        this.submit = submit;
        this.list = list;
        this.detail = detail;
        this.entries = entries;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<TestRunImportResponse> submit(@PathVariable String runId, @RequestHeader HttpHeaders headers,
                                                 MultipartHttpServletRequest request)
            throws IOException, HttpMediaTypeNotSupportedException {
        UUID run = RequestValues.uuid(runId, "runId");
        String route = "/api/v1/test-runs/" + run + "/imports";
        var key = new IdempotencyStore.Key("POST", route, WriteHeaders.idempotencyKey(headers));
        List<MultipartFile> files = request.getFiles("file");
        int fileCount = request.getMultiFileMap().values().stream().mapToInt(List::size).sum();
        if (files.size() != 1 || fileCount != 1) {
            throw DomainException.invalid("file", "Choose one JUnit XML file.");
        }
        var file = files.getFirst();
        if (file.getSize() > SubmitTestRunImportCommand.MAX_FILE_BYTES) {
            throw new MaxUploadSizeExceededException(SubmitTestRunImportCommand.MAX_FILE_BYTES);
        }
        validateMedia(file.getContentType());
        String[] links = request.getParameterValues("buildUrl");
        if (links != null && links.length != 1) {
            throw DomainException.invalid("buildUrl", "Provide one build URL.");
        }
        var command = new SubmitTestRunImportCommand(run, file.getOriginalFilename(),
                links == null ? null : links[0], file.getBytes());
        var result = submit.execute(command, key);
        ImportTracing.correlate(result.current().id(), null);
        org.slf4j.LoggerFactory.getLogger(TestRunImportController.class)
                .info("Import accepted importId={} replay={}", result.current().id(), result.replayed());
        return ResponseEntity.accepted().location(URI.create(route + "/" + result.current().id()))
                .header(WriteHeaders.IDEMPOTENCY_REPLAYED, Boolean.toString(result.replayed()))
                .body(TestRunImportResponse.from(result.current()));
    }

    @GetMapping
    PageResponse<TestRunImportResponse> list(@PathVariable String runId, @RequestParam(required = false) String page,
                                             @RequestParam(required = false) String size) {
        return PageResponse.from(list.execute(RequestValues.uuid(runId, "runId"), RequestValues.page(page, size)),
                TestRunImportResponse::from);
    }

    @GetMapping("/{importId}")
    TestRunImportResponse get(@PathVariable String runId, @PathVariable String importId) {
        return TestRunImportResponse.from(detail.execute(RequestValues.uuid(runId, "runId"),
                RequestValues.uuid(importId, "importId")));
    }

    @GetMapping("/{importId}/entries")
    PageResponse<TestRunImportEntryResponse> entries(@PathVariable String runId, @PathVariable String importId,
            @RequestParam(required = false) String disposition, @RequestParam(required = false) String page,
            @RequestParam(required = false) String size) {
        var filter = disposition == null ? null
                : RequestValues.enumeration(disposition, TestRunImportEntry.Disposition.class, "disposition");
        return PageResponse.from(entries.execute(RequestValues.uuid(runId, "runId"), RequestValues.uuid(importId, "importId"),
                filter, RequestValues.page(page, size)), TestRunImportEntryResponse::from);
    }

    private static void validateMedia(String value) throws HttpMediaTypeNotSupportedException {
        try {
            MediaType type = value == null ? MediaType.APPLICATION_OCTET_STREAM : MediaType.parseMediaType(value);
            if (FILE_MEDIA.stream().noneMatch(allowed -> allowed.equalsTypeAndSubtype(type))) {
                throw new HttpMediaTypeNotSupportedException(type, FILE_MEDIA);
            }
        } catch (InvalidMediaTypeException malformed) {
            throw new HttpMediaTypeNotSupportedException("Use an XML file.");
        }
    }
}
