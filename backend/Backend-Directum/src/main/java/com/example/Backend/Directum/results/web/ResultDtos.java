package com.example.Backend.Directum.results.web;

import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.participation.domain.EvaluatorCategory;
import com.example.Backend.Directum.survey.domain.SurveyStatus;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ResultDtos {

    public record SurveyResultSummary(
            UUID surveyId,
            String title,
            SurveyStatus status,
            Instant startDate,
            Instant endDate,
            long invited,
            long completed,
            double completionRate,
            Double averageRating,
            boolean is360,
            Instant createdAt
    ) {
    }

    public record TextAnswerDto(String value, String respondentName) {
    }

    public record QuestionResultDto(
            UUID questionId,
            String text,
            QuestionType type,
            long answersCount,
            Map<String, Long> distribution,
            Double average,
            List<TextAnswerDto> textAnswers
    ) {
    }

    public record CategoryResultDto(
            EvaluatorCategory category,
            long invited,
            long completed,
            Double average,
            List<QuestionResultDto> questions
    ) {
    }

    public record SurveyResultDetail(
            UUID surveyId,
            String title,
            String description,
            SurveyStatus status,
            Instant startDate,
            Instant endDate,
            boolean anonymous,
            boolean is360,
            String targetEmployeeName,
            long invited,
            long completed,
            double completionRate,
            Double averageRating,
            List<QuestionResultDto> questions,
            List<CategoryResultDto> categories
    ) {
    }

    public enum ReportFormat {
        DOCX,
        PDF
    }

    public record ExportFile(byte[] content, String filename, String contentType) {
    }
}
