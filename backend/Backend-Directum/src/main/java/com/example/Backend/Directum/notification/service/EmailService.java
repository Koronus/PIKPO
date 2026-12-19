package com.example.Backend.Directum.notification.service;

import com.example.Backend.Directum.common.config.AppProperties;
import com.example.Backend.Directum.notification.config.EmailConfig;
import com.example.Backend.Directum.notification.domain.MailLog;
import com.example.Backend.Directum.notification.domain.MailStatus;
import com.example.Backend.Directum.notification.domain.MailType;
import com.example.Backend.Directum.notification.repository.MailLogRepository;
import com.example.Backend.Directum.notification.sender.EmailMessage;
import com.example.Backend.Directum.notification.sender.EmailSender;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.participation.service.InvitationQueryService;
import com.example.Backend.Directum.participation.service.InvitationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * Формирование и учёт писем (FR-04, FR-15).
 * Отправка не откатывает запуск опроса: при сбое SMTP фиксируется FAILED,
 * приглашение остаётся в статусе INVITED для повторной попытки.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);
    private static final DateTimeFormatter DATE = DateTimeFormatter
            .ofPattern("dd.MM.yyyy HH:mm 'UTC'")
            .withZone(ZoneOffset.UTC);

    private final EmailSender emailSender;
    private final InvitationQueryService invitationQueryService;
    private final InvitationService invitationService;
    private final MailLogRepository mailLogRepository;
    private final AppProperties properties;

    public EmailService(JavaMailSender mailSender,
                        InvitationQueryService invitationQueryService,
                        InvitationService invitationService,
                        MailLogRepository mailLogRepository,
                        AppProperties properties) {

        this.emailSender = EmailConfig.create(mailSender, properties);
        this.invitationQueryService = invitationQueryService;
        this.invitationService = invitationService;
        this.mailLogRepository = mailLogRepository;
        this.properties = properties;
    }

    @Transactional
    public boolean sendInvitation(UUID invitationId) {
        Invitation invitation = invitationQueryService.byId(invitationId);
        if (invitation == null || invitation.getStatus() == InvitationStatus.COMPLETED
                || invitation.getStatus() == InvitationStatus.EXPIRED) {
            return false;
        }
        String subject = "Приглашение к участию в опросе: " + invitation.getSurvey().getTitle();
        String body = """
                Здравствуйте, %s!

                Вам назначен опрос «%s».
                Срок прохождения: %s.

                Пройти опрос: %s

                Письмо сформировано автоматически корпоративной платформой опросов Directum.
                """.formatted(
                invitation.getEmployee().getFullName(),
                invitation.getSurvey().getTitle(),
                DATE.format(invitation.getSurvey().getEndDate()),
                link(invitation.getToken()));
        return send(invitation, MailType.INVITATION, subject, body, true);
    }

    @Transactional
    public boolean sendReminder(UUID invitationId) {
        Invitation invitation = invitationQueryService.byId(invitationId);
        if (invitation == null || invitation.getStatus() == InvitationStatus.COMPLETED
                || invitation.getStatus() == InvitationStatus.EXPIRED) {
            return false;
        }
        String subject = "Напоминание: опрос «" + invitation.getSurvey().getTitle() + "»";
        String body = """
                Здравствуйте, %s!

                Напоминаем, что вы ещё не прошли опрос «%s».
                Срок прохождения истекает: %s.

                Пройти опрос: %s
                """.formatted(
                invitation.getEmployee().getFullName(),
                invitation.getSurvey().getTitle(),
                DATE.format(invitation.getSurvey().getEndDate()),
                link(invitation.getToken()));
        return send(invitation, MailType.REMINDER, subject, body, false);
    }

    private boolean send(Invitation invitation, MailType type, String subject, String body,
                         boolean markSent) {
        MailLog mailLog = new MailLog();
        mailLog.setInvitationId(invitation.getId());
        mailLog.setSurveyId(invitation.getSurvey().getId());
        mailLog.setRecipientEmail(invitation.getEmployee().getEmail());
        mailLog.setType(type);
        try {
            emailSender.send(new EmailMessage(invitation.getEmployee().getEmail(), subject, body));
            mailLog.setStatus(MailStatus.SENT);
            mailLogRepository.save(mailLog);
            if (markSent) {
                invitationService.markSent(invitation);
            } else {
                invitationService.markReminded(invitation);
            }
            return true;
        } catch (Exception ex) {
            // NFR-01: в лог только тип ошибки, без тела письма.
            log.warn("Email delivery failed: invitationId={}, type={}, error={}",
                    invitation.getId(), type, ex.getClass().getSimpleName());
            mailLog.setStatus(MailStatus.FAILED);
            mailLog.setError(ex.getClass().getSimpleName());
            mailLogRepository.save(mailLog);
            return false;
        }
    }

    public List<MailLog> logs(UUID surveyId) {
        return surveyId == null
                ? mailLogRepository.findTop200ByOrderByCreatedAtDesc()
                : mailLogRepository.findBySurveyIdOrderByCreatedAtDesc(surveyId);
    }

    private String link(String token) {
        String base = properties.getPublicBaseUrl();
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/take/" + token;
    }
}
