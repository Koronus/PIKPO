package com.example.Backend.Directum.notification.service;

import com.example.Backend.Directum.participation.service.SurveyLaunchedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Observer за фактом запуска опроса: рассылка выполняется после успешного коммита.
 * Благодаря этому откат транзакции не приводит к письмам с несуществующими ссылками.
 */
@Component
public class SurveyLaunchEmailListener {

    private static final Logger log = LoggerFactory.getLogger(SurveyLaunchEmailListener.class);

    private final EmailService emailService;

    public SurveyLaunchEmailListener(EmailService emailService) {
        this.emailService = emailService;
    }

    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSurveyLaunched(SurveyLaunchedEvent event) {
        if (!event.sendEmails()) {
            return;
        }
        log.info("Starting invitation emails for survey {}, count={}",
                event.surveyId(), event.invitationIds().size());
        for (var invitationId : event.invitationIds()) {
            emailService.sendInvitation(invitationId);
        }
    }
}
