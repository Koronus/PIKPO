package com.example.Backend.Directum.results.service;

import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.participation.domain.Answer;
import com.example.Backend.Directum.participation.domain.EvaluatorCategory;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.results.web.ResultDtos;
import com.example.Backend.Directum.survey.domain.Question;
import com.example.Backend.Directum.survey.domain.Survey;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Построение агрегированной аналитики по опросу (FR-09, FR-10, FR-13).
 * Модуль не знает, как получены приглашения и ответы — работает с уже
 * отфильтрованным набором, поэтому одинаково подходит для HR и руководителя.
 */
@Service
public class ResultDataBuilder {

    private final ObjectMapper objectMapper;

    public ResultDataBuilder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ResultDtos.SurveyResultDetail build(Survey survey,
                                               List<Invitation> invitations,
                                               List<Answer> answers) {
        Map<UUID, Invitation> invitationById = invitations.stream()
                .collect(Collectors.toMap(Invitation::getId, invitation -> invitation, (a, b) -> a));
        List<Answer> scoped = answers.stream()
                .filter(answer -> answer.getInvitation() != null
                        && invitationById.containsKey(answer.getInvitation().getId()))
                .toList();

        long invited = invitations.size();
        long completed = invitations.stream()
                .filter(invitation -> invitation.getStatus() == InvitationStatus.COMPLETED)
                .count();
        double completionRate = invited == 0 ? 0 : round(completed * 100.0 / invited);

        List<Question> questions = survey.getQuestions().stream()
                .sorted(Comparator.comparingInt(Question::getOrderIndex))
                .toList();

        List<ResultDtos.QuestionResultDto> questionResults = questions.stream()
                .map(question -> buildQuestion(survey, question, scoped))
                .toList();

        Double averageRating = overallAverage(scoped, questions);
        List<ResultDtos.CategoryResultDto> categories = survey.is360()
                ? buildCategories(survey, invitations, scoped, questions)
                : List.of();

        return new ResultDtos.SurveyResultDetail(
                survey.getId(),
                survey.getTitle(),
                survey.getDescription(),
                survey.getStatus(),
                survey.getStartDate(),
                survey.getEndDate(),
                survey.isAnonymous(),
                survey.is360(),
                survey.getTargetEmployee() == null ? null : survey.getTargetEmployee().getFullName(),
                invited,
                completed,
                completionRate,
                averageRating,
                questionResults,
                categories
        );
    }

    public ResultDtos.SurveyResultSummary summary(Survey survey,
                                                  List<Invitation> invitations,
                                                  List<Answer> answers) {
        ResultDtos.SurveyResultDetail detail = build(survey, invitations, answers);
        return new ResultDtos.SurveyResultSummary(
                detail.surveyId(),
                detail.title(),
                detail.status(),
                detail.startDate(),
                detail.endDate(),
                detail.invited(),
                detail.completed(),
                detail.completionRate(),
                detail.averageRating(),
                detail.is360(),
                survey.getCreatedAt()
        );
    }

    private ResultDtos.QuestionResultDto buildQuestion(Survey survey,
                                                       Question question,
                                                       List<Answer> answers) {
        List<Answer> questionAnswers = answers.stream()
                .filter(answer -> answer.getQuestion() != null
                        && answer.getQuestion().getId().equals(question.getId()))
                .toList();
        Map<String, Long> distribution = new LinkedHashMap<>();
        List<ResultDtos.TextAnswerDto> textAnswers = new ArrayList<>();
        Double average = null;

        switch (question.getType()) {
            case SINGLE_CHOICE, YES_NO -> {
                readOptions(question.getOptionsJson()).forEach(option -> distribution.put(option, 0L));
                for (Answer answer : questionAnswers) {
                    if (answer.getValueText() == null) {
                        continue;
                    }
                    distribution.merge(answer.getValueText(), 1L, Long::sum);
                }
            }
            case MULTIPLE_CHOICE -> {
                readOptions(question.getOptionsJson()).forEach(option -> distribution.put(option, 0L));
                for (Answer answer : questionAnswers) {
                    for (String value : readMultiValues(answer.getValueText())) {
                        distribution.merge(value, 1L, Long::sum);
                    }
                }
            }
            case SCALE -> {
                double sum = 0;
                int count = 0;
                for (Answer answer : questionAnswers) {
                    if (answer.getNumericValue() == null) {
                        continue;
                    }
                    sum += answer.getNumericValue();
                    count++;
                    String bucket = String.valueOf(answer.getNumericValue().intValue());
                    distribution.merge(bucket, 1L, Long::sum);
                }
                if (count > 0) {
                    average = round(sum / count);
                }
            }
            case TEXT -> {
                boolean maskAuthor = survey.isAnonymous() || survey.is360();
                for (Answer answer : questionAnswers) {
                    if (answer.getValueText() == null || answer.getValueText().isBlank()) {
                        continue;
                    }
                    String respondent = maskAuthor || answer.getInvitation() == null
                            || answer.getInvitation().getEmployee() == null
                            ? null
                            : answer.getInvitation().getEmployee().getFullName();
                    textAnswers.add(new ResultDtos.TextAnswerDto(answer.getValueText(), respondent));
                }
            }
            default -> {
                // Неизвестный тип не должен ломать выгрузку результатов.
            }
        }

        return new ResultDtos.QuestionResultDto(
                question.getId(),
                question.getText(),
                question.getType(),
                questionAnswers.size(),
                distribution,
                average,
                textAnswers
        );
    }

    private List<ResultDtos.CategoryResultDto> buildCategories(Survey survey,
                                                               List<Invitation> invitations,
                                                               List<Answer> answers,
                                                               List<Question> questions) {
        Map<EvaluatorCategory, List<Invitation>> byCategory = invitations.stream()
                .collect(Collectors.groupingBy(
                        invitation -> invitation.getEvaluatorCategory() == null
                                ? EvaluatorCategory.PEER : invitation.getEvaluatorCategory(),
                        LinkedHashMap::new,
                        Collectors.toList()));
        List<ResultDtos.CategoryResultDto> categories = new ArrayList<>();
        for (Map.Entry<EvaluatorCategory, List<Invitation>> entry : byCategory.entrySet()) {
            Set<UUID> ids = entry.getValue().stream().map(Invitation::getId).collect(Collectors.toSet());
            List<Answer> categoryAnswers = answers.stream()
                    .filter(answer -> answer.getInvitation() != null
                            && ids.contains(answer.getInvitation().getId()))
                    .toList();
            long completed = entry.getValue().stream()
                    .filter(invitation -> invitation.getStatus() == InvitationStatus.COMPLETED)
                    .count();
            List<ResultDtos.QuestionResultDto> questionResults = questions.stream()
                    .map(question -> buildQuestion(survey, question, categoryAnswers))
                    .toList();
            categories.add(new ResultDtos.CategoryResultDto(
                    entry.getKey(),
                    entry.getValue().size(),
                    completed,
                    overallAverage(categoryAnswers, questions),
                    questionResults
            ));
        }
        return categories;
    }

    private Double overallAverage(List<Answer> answers, List<Question> questions) {
        Set<UUID> scaleQuestionIds = questions.stream()
                .filter(question -> question.getType() == QuestionType.SCALE)
                .map(Question::getId)
                .collect(Collectors.toSet());
        double sum = 0;
        int count = 0;
        for (Answer answer : answers) {
            if (answer.getNumericValue() == null || answer.getQuestion() == null) {
                continue;
            }
            if (scaleQuestionIds.contains(answer.getQuestion().getId())) {
                sum += answer.getNumericValue();
                count++;
            }
        }
        return count == 0 ? null : round(sum / count);
    }

    private List<String> readOptions(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<String> readMultiValues(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception ex) {
            return List.of(json);
        }
    }

    private double round(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}
