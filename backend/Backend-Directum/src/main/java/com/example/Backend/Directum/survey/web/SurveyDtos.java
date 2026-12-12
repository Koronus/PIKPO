package com.example.Backend.Directum.survey.web;

import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.participation.domain.EvaluatorCategory;
import com.example.Backend.Directum.survey.domain.SurveyStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class SurveyDtos {

    public record QuestionInput(
            @jakarta.validation.constraints.NotBlank(message = "Введите текст вопроса")
            String text,
            @jakarta.validation.constraints.NotNull(message = "Укажите тип вопроса")
            QuestionType type,
            List<String> options,
            boolean required
    ) {
    }

    public record CreateSurveyRequest(
            @jakarta.validation.constraints.NotBlank(message = "Укажите тему опроса")
            @jakarta.validation.constraints.Size(min = 3, message = "Тема должна содержать минимум 3 символа")
            String title,
            String description,
            @jakarta.validation.constraints.NotNull(message = "Укажите дату начала")
            Instant startDate,
            @jakarta.validation.constraints.NotNull(message = "Укажите дату окончания")
            Instant endDate,
            UUID templateId,
            List<QuestionInput> questions,
            Integer autoDeleteDays,
            Boolean deleteAfterExport,
            boolean anonymous,
            boolean is360,
            UUID targetEmployeeId,
            SurveyStatus status
    ) {
    }

    public record UpdateSurveyRequest(
            @jakarta.validation.constraints.NotBlank(message = "Укажите тему опроса")
            @jakarta.validation.constraints.Size(min = 3, message = "Тема должна содержать минимум 3 символа")
            String title,
            String description,
            Instant startDate,
            Instant endDate,
            List<QuestionInput> questions,
            Integer autoDeleteDays,
            Boolean deleteAfterExport,
            Boolean anonymous,
            Boolean is360,
            UUID targetEmployeeId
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

    public record SurveyDto(
            UUID id,
            String title,
            String description,
            SurveyStatus status,
            String authorName,
            UUID templateId,
            Instant startDate,
            Instant endDate,
            Integer autoDeleteDays,
            boolean deleteAfterExport,
            boolean anonymous,
            boolean is360,
            UUID targetEmployeeId,
            String targetEmployeeName,
            Instant createdAt,
            Instant launchedAt,
            int questionsCount,
            long invitedCount,
            long completedCount,
            List<QuestionDto> questions
    ) {
    }

    public record ParticipantInput(
            @jakarta.validation.constraints.NotNull(message = "Укажите сотрудника")
            UUID employeeId,
            EvaluatorCategory category
    ) {
    }

    public record LaunchRequest(
            List<ParticipantInput> participants,
            Boolean sendEmails
    ) {
    }

    public record LaunchResponse(
            UUID surveyId,
            SurveyStatus status,
            int invitationsGenerated,
            boolean emailsQueued
    ) {
    }

    public record SurveyStatsDto(
            long invited,
            long sent,
            long reminded,
            long completed,
            long totalInvited,
            double completionRate
    ) {
    }

    public record DeleteResponse(UUID id, String message) {
    }
}
