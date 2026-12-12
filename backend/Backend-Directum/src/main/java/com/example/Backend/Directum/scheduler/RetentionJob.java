package com.example.Backend.Directum.scheduler;

import com.example.Backend.Directum.common.config.AppProperties;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.survey.repository.SurveyRepository;
import com.example.Backend.Directum.survey.service.SurveyDeletionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Автоудаление опросов по сроку хранения (FR-12).
 * Учитывается индивидуальный срок опроса, иначе — глобальная настройка.
 */
@Component
public class RetentionJob extends AbstractScheduledJob {

    private final SurveyRepository surveyRepository;
    private final SurveyDeletionService deletionService;
    private final AppProperties properties;

    public RetentionJob(SurveyRepository surveyRepository,
                        SurveyDeletionService deletionService,
                        AppProperties properties) {
        this.surveyRepository = surveyRepository;
        this.deletionService = deletionService;
        this.properties = properties;
    }

    @Scheduled(cron = "${app.jobs.retention-cron:0 30 2 * * *}")
    public void run() {
        runGuarded();
    }

    @Override
    protected String name() {
        return "retention";
    }

    @Override
    protected int execute() {
        Instant now = Instant.now();
        List<Survey> candidates = surveyRepository.findAll().stream()
                .filter(survey -> survey.getStatus() == SurveyStatus.COMPLETED
                        || survey.getStatus() == SurveyStatus.EXPIRED)
                .toList();
        int deleted = 0;
        for (Survey survey : candidates) {
            int days = survey.getAutoDeleteDays() == null
                    ? properties.getRetention().getDefaultDays()
                    : survey.getAutoDeleteDays();
            if (days <= 0 || survey.getEndDate() == null) {
                continue;
            }
            Instant deleteAt = survey.getEndDate().plus(days, ChronoUnit.DAYS);
            if (deleteAt.isBefore(now)) {
                deletionService.delete(survey.getId(), "RETENTION");
                deleted++;
            }
        }
        return deleted;
    }
}
