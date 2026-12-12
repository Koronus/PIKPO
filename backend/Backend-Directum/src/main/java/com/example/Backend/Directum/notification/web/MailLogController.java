package com.example.Backend.Directum.notification.web;

import com.example.Backend.Directum.notification.domain.MailLog;
import com.example.Backend.Directum.notification.service.EmailService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/mail-logs")
@PreAuthorize("hasRole('HR')")
public class MailLogController {

    private final EmailService emailService;

    public MailLogController(EmailService emailService) {
        this.emailService = emailService;
    }

    @GetMapping
    public List<MailLogDto> list(@RequestParam(required = false) UUID surveyId) {
        return emailService.logs(surveyId).stream().map(MailLogDto::from).toList();
    }

    public record MailLogDto(
            UUID id,
            UUID invitationId,
            UUID surveyId,
            String recipientEmail,
            String type,
            String status,
            String error,
            Instant createdAt
    ) {
        static MailLogDto from(MailLog log) {
            return new MailLogDto(log.getId(), log.getInvitationId(), log.getSurveyId(),
                    log.getRecipientEmail(), log.getType().name(), log.getStatus().name(),
                    log.getError(), log.getCreatedAt());
        }
    }
}
