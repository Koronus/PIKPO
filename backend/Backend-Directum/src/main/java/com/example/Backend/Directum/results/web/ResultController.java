package com.example.Backend.Directum.results.web;

import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.results.service.ResultExportService;
import com.example.Backend.Directum.results.service.ResultsService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Результаты и экспорт отчётов (FR-09, FR-10, FR-11).
 * Агрегированные результаты доступны HR и руководителям.
 */
@RestController
@RequestMapping("/results")
@PreAuthorize("hasAnyRole('HR','MANAGER')")
public class ResultController {

    private final ResultsService resultsService;
    private final ResultExportService exportService;

    public ResultController(ResultsService resultsService,
                            ResultExportService exportService) {
        this.resultsService = resultsService;
        this.exportService = exportService;
    }

    @GetMapping
    public List<ResultDtos.SurveyResultSummary> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return resultsService.list(user);
    }

    @GetMapping("/{surveyId}")
    public ResultDtos.SurveyResultDetail detail(@PathVariable UUID surveyId,
                                                @AuthenticationPrincipal AuthenticatedUser user) {
        return resultsService.detail(surveyId, user);
    }

    @GetMapping("/{surveyId}/export")
    public ResponseEntity<byte[]> preview(@PathVariable UUID surveyId,
                                          @RequestParam(defaultValue = "DOCX") ResultDtos.ReportFormat format,
                                          @AuthenticationPrincipal AuthenticatedUser user) {
        return download(exportService.export(surveyId, format, false, user));
    }

    @PostMapping("/{surveyId}/export")
    public ResponseEntity<byte[]> exportAndDelete(@PathVariable UUID surveyId,
                                                  @RequestParam(defaultValue = "DOCX") ResultDtos.ReportFormat format,
                                                  @RequestParam(defaultValue = "true") boolean delete,
                                                  @AuthenticationPrincipal AuthenticatedUser user) {
        return download(exportService.export(surveyId, format, delete, user));
    }

    private ResponseEntity<byte[]> download(ResultDtos.ExportFile file) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(file.filename(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.parseMediaType(file.contentType()))
                .contentLength(file.content().length)
                .body(file.content());
    }
}
