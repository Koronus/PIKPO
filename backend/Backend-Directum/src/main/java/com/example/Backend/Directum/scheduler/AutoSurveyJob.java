package com.example.Backend.Directum.scheduler;

import com.example.Backend.Directum.automation.service.AutomationService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Ежедневная проверка календарных HR-событий и автосоздание опросов (FR-08).
 */
@Component
public class AutoSurveyJob extends AbstractScheduledJob {

    private final AutomationService automationService;

    public AutoSurveyJob(AutomationService automationService) {
        this.automationService = automationService;
    }

    @Scheduled(cron = "${app.jobs.auto-survey-cron:0 0 6 * * *}")
    public void run() {
        runGuarded();
    }

    @Override
    protected String name() {
        return "auto-survey";
    }

    @Override
    protected int execute() {
        return automationService.processNewbieRules();
    }
}
