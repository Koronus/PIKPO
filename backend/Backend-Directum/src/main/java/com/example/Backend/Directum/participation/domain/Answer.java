package com.example.Backend.Directum.participation.domain;

import com.example.Backend.Directum.survey.domain.Question;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

/**
 * Ответ сотрудника. Уникальность (приглашение, вопрос) исключает дублирование.
 */
@Entity
@Table(name = "answers",
        uniqueConstraints = @UniqueConstraint(name = "uk_answers_invitation_question",
                columnNames = {"invitation_id", "question_id"}),
        indexes = @Index(name = "idx_answers_question", columnList = "question_id"))
@Getter
@Setter
@NoArgsConstructor
public class Answer {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invitation_id", nullable = false)
    private Invitation invitation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(name = "value_text", length = 4000)
    private String valueText;

    @Column(name = "numeric_value")
    private Double numericValue;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
}
