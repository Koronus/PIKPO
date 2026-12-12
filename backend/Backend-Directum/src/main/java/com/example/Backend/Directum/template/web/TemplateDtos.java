package com.example.Backend.Directum.template.web;

import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.template.domain.TemplateStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class TemplateDtos {

    public record QuestionInput(
            @jakarta.validation.constraints.NotBlank(message = "Введите текст вопроса")
            String text,
            @jakarta.validation.constraints.NotNull(message = "Укажите тип вопроса")
            QuestionType type,
            List<String> options,
            boolean required
    ) {
    }

    public record TemplateRequest(
            @jakarta.validation.constraints.NotBlank(message = "Укажите название шаблона")
            @jakarta.validation.constraints.Size(min = 3, message = "Название должно содержать минимум 3 символа")
            String title,
            String description,
            List<QuestionInput> questions
    ) {
    }

    public record QuestionDto(
            UUID id,
            String text,
            QuestionType type,
            List<String> options,
            boolean required,
            int orderIndex
    ) {
    }

    public record TemplateDto(
            UUID id,
            String title,
            String description,
            String authorName,
            TemplateStatus status,
            int questionsCount,
            Instant updatedAt,
            List<QuestionDto> questions
    ) {
    }

    public record ArchiveResponse(UUID id, TemplateStatus status) {
    }
}
