package com.example.Backend.Directum.scheduler;

import com.example.Backend.Directum.common.config.AppProperties;
import com.example.Backend.Directum.notification.service.EmailService;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.participation.repository.InvitationRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Напоминания о незавершённых опросах за N дней до окончания (FR-04 AC-2).
 */
@Component
public class ReminderJob extends AbstractScheduledJob {

    private final InvitationRepository invitationRepository;
    private final EmailService emailService;
    private final AppProperties properties;

    public ReminderJob(InvitationRepository invitationRepository,
                       EmailService emailService,
                       AppProperties properties) {
        this.invitationRepository = invitationRepository;
        this.emailService = emailService;
        this.properties = properties;
    }

    @Scheduled(cron = "${app.jobs.reminder-cron:0 0 9 * * *}")
    public void run() {
        runGuarded();
    }

    @Override
    protected String name() {
        return "reminder";
    }

    @Override
    protected int execute() {
        Instant now = Instant.now();
        Instant until = now.plus(properties.getReminder().getDaysBeforeEnd(), ChronoUnit.DAYS);
        List<Invitation> invitations = invitationRepository.findForReminder(
                now, until,
                List.of(InvitationStatus.SENT, InvitationStatus.REMINDED, InvitationStatus.INVITED));
        int sent = 0;
        for (Invitation invitation : invitations) {
            if (invitation.getRemindedAt() != null
                    && invitation.getRemindedAt().isAfter(now.minus(20, ChronoUnit.HOURS))) {
                continue;
            }
            if (emailService.sendReminder(invitation.getId())) {
                sent++;
            }
        }
        return sent;
    }
}
