package com.example.Backend.Directum.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Лог отправки писем (FR-04 AC-4, FR-15).
 */
@Entity
@Table(name = "mail_logs", indexes = @Index(name = "idx_mail_logs_survey", columnList = "survey_id"))
@Getter
@Setter
@NoArgsConstructor
public class MailLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "invitation_id")
    private UUID invitationId;

    @Column(name = "survey_id")
    private UUID surveyId;

    @Column(name = "recipient_email", nullable = false, length = 255)
    private String recipientEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private MailType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private MailStatus status;

    @Column(length = 1000)
    private String error;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
