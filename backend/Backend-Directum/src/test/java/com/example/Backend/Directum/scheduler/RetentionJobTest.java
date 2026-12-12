package com.example.Backend.Directum.scheduler;

import com.example.Backend.Directum.common.config.AppProperties;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.survey.repository.SurveyRepository;
import com.example.Backend.Directum.survey.service.SurveyDeletionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RetentionJobTest {

    private SurveyRepository surveyRepository;
    private SurveyDeletionService deletionService;
    private RetentionJob job;

    @BeforeEach
    void setUp() {
        surveyRepository = mock(SurveyRepository.class);
        deletionService = mock(SurveyDeletionService.class);
        AppProperties properties = new AppProperties();
        properties.getRetention().setDefaultDays(30);
        job = new RetentionJob(surveyRepository, deletionService, properties);
    }

    private Survey survey(SurveyStatus status, int daysSinceEnd, Integer autoDeleteDays) {
        Survey survey = new Survey();
        survey.setId(UUID.randomUUID());
        survey.setTitle("Опрос для retention");
        survey.setStatus(status);
        survey.setStartDate(Instant.now().minus(90, ChronoUnit.DAYS));
        survey.setEndDate(Instant.now().minus(daysSinceEnd, ChronoUnit.DAYS));
        survey.setAutoDeleteDays(autoDeleteDays);
        return survey;
    }

    @Test
    void deletesCompletedSurveyAfterRetentionPeriod() {
        Survey survey = survey(SurveyStatus.COMPLETED, 40, 30);
        when(surveyRepository.findAll()).thenReturn(List.of(survey));

        job.run();

        verify(deletionService).delete(survey.getId(), "RETENTION");
    }

    @Test
    void keepsSurveyInsideRetentionPeriod() {
        Survey survey = survey(SurveyStatus.COMPLETED, 10, 30);
        when(surveyRepository.findAll()).thenReturn(List.of(survey));

        job.run();

        verify(deletionService, never()).delete(survey.getId(), "RETENTION");
    }

    @Test
    void usesGlobalDefaultWhenSurveyHasNoOwnRetention() {
        Survey survey = survey(SurveyStatus.EXPIRED, 40, null);
        when(surveyRepository.findAll()).thenReturn(List.of(survey));

        job.run();

        verify(deletionService).delete(survey.getId(), "RETENTION");
    }

    @Test
    void skipsActiveSurveysAndZeroRetention() {
        Survey active = survey(SurveyStatus.ACTIVE, 40, 30);
        Survey forever = survey(SurveyStatus.COMPLETED, 40, 0);
        when(surveyRepository.findAll()).thenReturn(List.of(active, forever));

        job.run();

        verify(deletionService, never()).delete(active.getId(), "RETENTION");
        verify(deletionService, never()).delete(forever.getId(), "RETENTION");
    }
}
