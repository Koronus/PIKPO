package com.example.Backend.Directum.participation.domain;

import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.user.domain.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Персональная пригласительная ссылка (FR-01, FR-04, FR-15).
 */
@Entity
@Table(name = "invitations", indexes = {
        @Index(name = "idx_invitations_survey", columnList = "survey_id"),
        @Index(name = "idx_invitations_employee", columnList = "employee_id"),
        @Index(name = "idx_invitations_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
public class Invitation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "survey_id", nullable = false)
    private Survey survey;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private AppUser employee;

    @Column(nullable = false, unique = true, length = 128)
    private String token;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private InvitationStatus status = InvitationStatus.INVITED;

    @Enumerated(EnumType.STRING)
    @Column(name = "evaluator_category", length = 32)
    private EvaluatorCategory evaluatorCategory;

    @Column(name = "invited_at", nullable = false)
    private Instant invitedAt = Instant.now();

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "reminded_at")
    private Instant remindedAt;

    @Column(name = "completed_at")
    private Instant completedAt;
}
