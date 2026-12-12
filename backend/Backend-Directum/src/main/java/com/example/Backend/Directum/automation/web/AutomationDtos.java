package com.example.Backend.Directum.automation.web;

import com.example.Backend.Directum.automation.domain.EventType;
import com.example.Backend.Directum.automation.domain.TargetRole;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class AutomationDtos {

    public record RuleRequest(
            @jakarta.validation.constraints.NotBlank(message = "Укажите название правила")
            String name,
            @jakarta.validation.constraints.NotNull(message = "Укажите тип события")
            EventType eventType,
            @jakarta.validation.constraints.NotNull(message = "Выберите шаблон")
            UUID templateId,
            @jakarta.validation.constraints.NotNull(message = "Укажите целевую аудиторию")
            TargetRole targetRole,
            Integer offsetDays,
            Boolean active
    ) {
    }

    public record RuleDto(
            UUID id,
            String name,
            EventType eventType,
            UUID templateId,
            String templateTitle,
            TargetRole targetRole,
            Integer offsetDays,
            boolean active,
            String authorName,
            Instant createdAt
    ) {
    }

    public record WebhookRequest(
            @jakarta.validation.constraints.NotNull(message = "Укажите тип события")
            EventType eventType,
            @jakarta.validation.constraints.NotBlank(message = "Укажите ID сотрудника")
            String employeeId,
            Instant occurredAt
    ) {
    }

    public record WebhookResponse(String status, int createdSurveys, String message) {
    }

    public record EventLogDto(
            UUID id,
            String eventType,
            UUID employeeId,
            String externalEmployeeId,
            String status,
            String message,
            Instant createdAt
    ) {
    }
}
