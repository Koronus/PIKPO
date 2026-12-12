package com.example.Backend.Directum.participation.web;

import com.example.Backend.Directum.common.domain.QuestionType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class PublicSurveyDtos {

    public record PublicQuestionDto(
            UUID id,
            String text,
            QuestionType type,
            List<String> options,
            boolean required
    ) {
    }

    public record PublicSurveyDto(
            UUID surveyId,
            UUID invitationId,
            String surveyTitle,
            String description,
            Instant startDate,
            Instant endDate,
            boolean anonymous,
            String participantName,
            List<PublicQuestionDto> questions
    ) {
    }

    public record AnswerInput(
            @jakarta.validation.constraints.NotNull(message = "Укажите вопрос")
            UUID questionId,
            String value,
            List<String> values
    ) {
    }

    public record SubmitAnswersRequest(
            @jakarta.validation.constraints.NotEmpty(message = "Добавьте ответы")
            List<AnswerInput> answers
    ) {
    }

    public record SubmitResponse(String message, String surveyTitle) {
    }
}
