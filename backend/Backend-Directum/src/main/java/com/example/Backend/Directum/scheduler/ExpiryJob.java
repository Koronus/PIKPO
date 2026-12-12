package com.example.Backend.Directum.scheduler;

import com.example.Backend.Directum.common.audit.AuditService;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.participation.repository.InvitationRepository;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.survey.repository.SurveyRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.List;

/**
 * Перевод просроченных опросов в EXPIRED и блокировка оставшихся ссылок (FR-14).
 */
@Component
public class ExpiryJob extends AbstractScheduledJob {

    private final SurveyRepository surveyRepository;
    private final InvitationRepository invitationRepository;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;

    public ExpiryJob(SurveyRepository surveyRepository,
                     InvitationRepository invitationRepository,
                     AuditService auditService,
                     TransactionTemplate transactionTemplate) {
        this.surveyRepository = surveyRepository;
        this.invitationRepository = invitationRepository;
        this.auditService = auditService;
        this.transactionTemplate = transactionTemplate;
    }

    @Scheduled(cron = "${app.jobs.expiry-cron:0 */15 * * * *}")
    public void run() {
        runGuarded();
    }

    @Override
    protected String name() {
        return "expiry";
    }

    @Override
    protected int execute() {
        Integer processed = transactionTemplate.execute(status -> expireSurveys());
        return processed == null ? 0 : processed;
    }

    private int expireSurveys() {
        List<Survey> expired = surveyRepository.findExpired(SurveyStatus.ACTIVE, Instant.now());
        int processed = 0;
        for (Survey survey : expired) {
            survey.setStatus(SurveyStatus.EXPIRED);
            surveyRepository.save(survey);
            List<Invitation> pending = invitationRepository.findBySurveyIdAndStatusIn(
                    survey.getId(),
                    List.of(InvitationStatus.INVITED, InvitationStatus.SENT, InvitationStatus.REMINDED));
            for (Invitation invitation : pending) {
                invitation.setStatus(InvitationStatus.EXPIRED);
            }
            invitationRepository.saveAll(pending);
            auditService.recordSystem("SURVEY_EXPIRED", "SURVEY", survey.getId().toString(),
                    "endDate=" + survey.getEndDate());
            processed++;
        }
        return processed;
    }
}
