package com.example.Backend.Directum.results.service;

import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.results.export.ReportExporterFactory;
import com.example.Backend.Directum.results.web.ResultDtos;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.service.SurveyDeletionService;
import com.example.Backend.Directum.survey.service.SurveyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Экспорт отчёта и удаление опроса после успешной выгрузки (FR-11).
 * Файл формируется до удаления; если генерация или удаление падают,
 * транзакция откатывается и данные не теряются.
 */
@Service
public class ResultExportService {

    private final ResultsService resultsService;
    private final SurveyService surveyService;
    private final ReportExporterFactory exporterFactory;
    private final SurveyDeletionService deletionService;

    public ResultExportService(ResultsService resultsService,
                               SurveyService surveyService,
                               ReportExporterFactory exporterFactory,
                               SurveyDeletionService deletionService) {
        this.resultsService = resultsService;
        this.surveyService = surveyService;
        this.exporterFactory = exporterFactory;
        this.deletionService = deletionService;
    }

    @Transactional
    public ResultDtos.ExportFile export(UUID surveyId,
                                        ResultDtos.ReportFormat format,
                                        boolean deleteAfterExport,
                                        AuthenticatedUser actor) {
        Survey survey = surveyService.require(surveyId);
        ResultDtos.SurveyResultDetail detail = resultsService.detail(surveyId, actor);
        byte[] content = exporterFactory.get(format).export(detail);
        String extension = format == ResultDtos.ReportFormat.PDF ? "pdf" : "docx";
        String filename = "survey-report-" + surveyId + "." + extension;
        String contentType = format == ResultDtos.ReportFormat.PDF
                ? "application/pdf"
                : "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        if (deleteAfterExport && survey.isDeleteAfterExport()) {
            deletionService.delete(surveyId, "EXPORTED");
        }
        return new ResultDtos.ExportFile(content, filename, contentType);
    }
}
