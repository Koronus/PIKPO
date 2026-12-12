package com.example.Backend.Directum.settings.web;

import com.example.Backend.Directum.common.config.AppProperties;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Настройки прототипа (FR-12, FR-18). Секреты никогда не возвращаются клиенту.
 * Изменения действуют до перезапуска и не заменяют конфигурацию окружения.
 */
@RestController
@RequestMapping("/settings")
public class SettingsController {

    private final AppProperties properties;

    public SettingsController(AppProperties properties) {
        this.properties = properties;
    }

    @GetMapping
    @PreAuthorize("hasRole('HR')")
    public SettingsDto get() {
        return new SettingsDto(
                properties.getPublicBaseUrl(),
                properties.getMail().isEnabled(),
                properties.getRetention().getDefaultDays(),
                properties.getReminder().getDaysBeforeEnd(),
                properties.getWebhook().getToken() != null && !properties.getWebhook().getToken().isBlank(),
                properties.getSeed().isEnabled()
        );
    }

    @PatchMapping
    @PreAuthorize("hasRole('HR')")
    public SettingsDto update(@RequestBody SettingsUpdate request) {
        if (request.retentionDays() != null) {
            if (request.retentionDays() < 1 || request.retentionDays() > 3650) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Срок хранения должен быть от 1 до 3650 дней");
            }
            properties.getRetention().setDefaultDays(request.retentionDays());
        }
        if (request.reminderDays() != null) {
            if (request.reminderDays() < 0 || request.reminderDays() > 60) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Напоминание должно быть за 0–60 дней до окончания");
            }
            properties.getReminder().setDaysBeforeEnd(request.reminderDays());
        }
        return get();
    }

    public record SettingsDto(
            String publicBaseUrl,
            boolean mailEnabled,
            int retentionDays,
            int reminderDays,
            boolean webhookConfigured,
            boolean seedEnabled
    ) {
    }

    public record SettingsUpdate(Integer retentionDays, Integer reminderDays) {
    }
}
