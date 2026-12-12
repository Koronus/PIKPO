package com.example.Backend.Directum.survey.domain;

import com.example.Backend.Directum.template.domain.Template;
import com.example.Backend.Directum.user.domain.AppUser;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Конкретный опрос (FR-02, FR-03, FR-13). Вопросы — отдельные сущности,
 * скопированные из шаблона; изменение шаблона не влияет на опрос.
 */
@Entity
@Table(name = "surveys")
@Getter
@Setter
@NoArgsConstructor
public class Survey {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SurveyStatus status = SurveyStatus.DRAFT;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private AppUser author;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "template_id")
    private Template template;

    @Column(name = "start_date", nullable = false)
    private Instant startDate;

    @Column(name = "end_date", nullable = false)
    private Instant endDate;

    /** Срок автоудаления после окончания опроса (FR-12). NULL — глобальная настройка. */
    @Column(name = "auto_delete_days")
    private Integer autoDeleteDays;

    @Column(name = "delete_after_export", nullable = false)
    private boolean deleteAfterExport = true;

    @Column(nullable = false)
    private boolean anonymous = false;

    @Column(name = "is_360", nullable = false)
    private boolean is360 = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "target_employee_id")
    private AppUser targetEmployee;

    @Column(name = "automation_key", unique = true, length = 255)
    private String automationKey;

    @OneToMany(mappedBy = "survey", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Question> questions = new ArrayList<>();

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "launched_at")
    private Instant launchedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    public void addQuestion(Question question) {
        question.setSurvey(this);
        questions.add(question);
    }

    public boolean isAvailable(Instant now) {
        return status == SurveyStatus.ACTIVE
                && startDate != null && !now.isBefore(startDate)
                && endDate != null && now.isBefore(endDate);
    }
}
