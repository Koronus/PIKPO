package com.example.Backend.Directum.results.service;

import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.results.export.ReportExporter;
import com.example.Backend.Directum.results.export.ReportExporterFactory;
import com.example.Backend.Directum.results.web.ResultDtos;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.survey.service.SurveyDeletionService;
import com.example.Backend.Directum.survey.service.SurveyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResultExportServiceTest {

    private ResultsService resultsService;
    private SurveyService surveyService;
    private ReportExporterFactory exporterFactory;
    private SurveyDeletionService deletionService;
    private ResultExportService exportService;

    private Survey survey;
    private UUID surveyId;
    private AuthenticatedUser actor;

    @BeforeEach
    void setUp() {
        resultsService = mock(ResultsService.class);
        surveyService = mock(SurveyService.class);
        exporterFactory = mock(ReportExporterFactory.class);
        deletionService = mock(SurveyDeletionService.class);
        exportService = new ResultExportService(resultsService, surveyService, exporterFactory, deletionService);

        surveyId = UUID.randomUUID();
        survey = new Survey();
        survey.setId(surveyId);
        survey.setTitle("Опрос");
        survey.setStatus(SurveyStatus.ACTIVE);
        survey.setStartDate(Instant.now().minusSeconds(60));
        survey.setEndDate(Instant.now().plusSeconds(60));
        actor = new AuthenticatedUser(UUID.randomUUID(), "hr@directum.ru", Role.HR);

        ResultDtos.SurveyResultDetail detail = new ResultDtos.SurveyResultDetail(
                surveyId, "Опрос", null, SurveyStatus.ACTIVE,
                survey.getStartDate(), survey.getEndDate(), false, false, null,
                0, 0, 0.0, null, List.of(), List.of());

        when(surveyService.require(surveyId)).thenReturn(survey);
        when(resultsService.detail(surveyId, actor)).thenReturn(detail);
        ReportExporter exporter = mock(ReportExporter.class);
        when(exporter.export(any())).thenReturn(new byte[]{1, 2, 3});
        when(exporterFactory.get(ResultDtos.ReportFormat.DOCX)).thenReturn(exporter);
    }

    @Test
    void deletesSurveyAfterSuccessfulExportWhenFlagEnabled() {
        survey.setDeleteAfterExport(true);

        ResultDtos.ExportFile file = exportService.export(surveyId, ResultDtos.ReportFormat.DOCX, true, actor);

        assertThat(file.content()).containsExactly(1, 2, 3);
        assertThat(file.filename()).endsWith(".docx");
        verify(deletionService).delete(surveyId, "EXPORTED");
    }

    @Test
    void keepsSurveyWhenDeleteFlagDisabled() {
        survey.setDeleteAfterExport(false);

        exportService.export(surveyId, ResultDtos.ReportFormat.DOCX, true, actor);

        verify(deletionService, never()).delete(eq(surveyId), any());
    }

    @Test
    void previewNeverDeletesSurvey() {
        survey.setDeleteAfterExport(true);

        exportService.export(surveyId, ResultDtos.ReportFormat.DOCX, false, actor);

        verify(deletionService, never()).delete(eq(surveyId), any());
    }
}
