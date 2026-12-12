package com.example.Backend.Directum.scheduler;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Ручной запуск регламентных заданий для демонстрации и отладки.
 * Доступен только HR; в production заменяется внешним планировщиком.
 */
@RestController
@RequestMapping("/admin/jobs")
@PreAuthorize("hasRole('HR')")
public class JobAdminController {

    private final ReminderJob reminderJob;
    private final ExpiryJob expiryJob;
    private final RetentionJob retentionJob;
    private final AutoSurveyJob autoSurveyJob;

    public JobAdminController(ReminderJob reminderJob,
                              ExpiryJob expiryJob,
                              RetentionJob retentionJob,
                              AutoSurveyJob autoSurveyJob) {
        this.reminderJob = reminderJob;
        this.expiryJob = expiryJob;
        this.retentionJob = retentionJob;
        this.autoSurveyJob = autoSurveyJob;
    }

    @PostMapping("/{name}")
    public Map<String, String> run(@PathVariable String name) {
        switch (name) {
            case "reminder" -> reminderJob.run();
            case "expiry" -> expiryJob.run();
            case "retention" -> retentionJob.run();
            case "auto-survey", "autoSurvey" -> autoSurveyJob.run();
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Неизвестное задание: " + name);
        }
        return Map.of("status", "started", "job", name);
    }
}
