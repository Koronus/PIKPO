package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.common.audit.AuditService;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.survey.repository.SurveyRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Observer: когда завершено последнее приглашение, опрос автоматически переходит в COMPLETED.
 * Бизнес-логика прохождения не знает о сводном статусе опроса.
 */
@Component
public class SurveyCompletionListener {

    private final SurveyRepository surveyRepository;
    private final InvitationQueryService invitationQueryService;
    private final AuditService auditService;

    public SurveyCompletionListener(SurveyRepository surveyRepository,
                                    InvitationQueryService invitationQueryService,
                                    AuditService auditService) {
        this.surveyRepository = surveyRepository;
        this.invitationQueryService = invitationQueryService;
        this.auditService = auditService;
    }

    @EventListener
    @Transactional(propagation = Propagation.REQUIRED)
    public void onInvitationCompleted(InvitationCompletedEvent event) {
        Survey survey = surveyRepository.findById(event.surveyId()).orElse(null);
        if (survey == null || survey.getStatus() != SurveyStatus.ACTIVE) {
            return;
        }
        if (invitationQueryService.pendingCount(survey.getId()) == 0) {
            survey.setStatus(SurveyStatus.COMPLETED);
            survey.setCompletedAt(Instant.now());
            surveyRepository.save(survey);
            auditService.recordSystem("SURVEY_COMPLETED", "SURVEY",
                    survey.getId().toString(), "all invitations completed");
        }
    }
}
