package com.example.Backend.Directum.survey.service;

import com.example.Backend.Directum.common.audit.AuditService;
import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.repository.SurveyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Физическое удаление опроса (FR-11, FR-12, FR-18).
 * Сначала удаляются ответы и приглашения (ссылки становятся недействительными),
 * затем вопросы и сам опрос. Факт удаления фиксируется в аудите.
 */
@Service
public class SurveyDeletionService {

    private final SurveyRepository surveyRepository;
    private final ParticipationCleanupPort cleanupPort;
    private final AuditService auditService;

    public SurveyDeletionService(SurveyRepository surveyRepository,
                                 ParticipationCleanupPort cleanupPort,
                                 AuditService auditService) {
        this.surveyRepository = surveyRepository;
        this.cleanupPort = cleanupPort;
        this.auditService = auditService;
    }

    @Transactional
    public String delete(UUID surveyId, String reason) {
        Survey survey = surveyRepository.findById(surveyId)
                .orElseThrow(() -> ApiException.notFound("Опрос не найден"));
        String title = survey.getTitle();
        cleanupPort.deleteAllForSurvey(surveyId);
        surveyRepository.delete(survey);
        surveyRepository.flush();
        auditService.record("SURVEY_DELETED", "SURVEY", surveyId.toString(),
                "reason=" + reason + ", title=" + title);
        return title;
    }
}
