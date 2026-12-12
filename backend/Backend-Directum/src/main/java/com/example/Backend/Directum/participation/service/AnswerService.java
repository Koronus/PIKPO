package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.participation.domain.Answer;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.repository.AnswerRepository;
import com.example.Backend.Directum.participation.web.PublicSurveyDtos;
import com.example.Backend.Directum.survey.domain.Question;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.service.SurveyService;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Приём и валидация ответов (FR-01, FR-14).
 * Все проверки сроков выполняются до записи, чтобы API не сохранял ответы после дедлайна.
 */
@Service
public class AnswerService {

    private final InvitationAccessService accessService;
    private final InvitationService invitationService;
    private final AnswerRepository answerRepository;
    private final SurveyService surveyService;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    public AnswerService(InvitationAccessService accessService,
                         InvitationService invitationService,
                         AnswerRepository answerRepository,
                         SurveyService surveyService,
                         ObjectMapper objectMapper,
                         ApplicationEventPublisher eventPublisher) {
        this.accessService = accessService;
        this.invitationService = invitationService;
        this.answerRepository = answerRepository;
        this.surveyService = surveyService;
        this.objectMapper = objectMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public PublicSurveyDtos.SubmitResponse submit(String token,
                                                  PublicSurveyDtos.SubmitAnswersRequest request) {
        Invitation invitation = accessService.requireAvailable(token);
        Survey survey = invitation.getSurvey();
        List<Question> questions = survey.getQuestions();
        Map<UUID, PublicSurveyDtos.AnswerInput> inputByQuestion = new LinkedHashMap<>();
        for (PublicSurveyDtos.AnswerInput input : request.answers()) {
            if (input.questionId() == null) {
                throw ApiException.badRequest("Не указан вопрос");
            }
            if (inputByQuestion.putIfAbsent(input.questionId(), input) != null) {
                throw ApiException.badRequest("На один вопрос можно дать только один ответ");
            }
        }
        Set<UUID> questionIds = new HashSet<>();
        questions.forEach(question -> questionIds.add(question.getId()));
        for (UUID questionId : inputByQuestion.keySet()) {
            if (!questionIds.contains(questionId)) {
                throw ApiException.badRequest("Вопрос не относится к данному опросу");
            }
        }

        List<Answer> answers = new ArrayList<>();
        for (Question question : questions) {
            PublicSurveyDtos.AnswerInput input = inputByQuestion.get(question.getId());
            if (isEmpty(input)) {
                if (question.isRequired()) {
                    throw ApiException.badRequest("Ответьте на обязательный вопрос: " + question.getText());
                }
                continue;
            }
            answers.add(buildAnswer(invitation, question, input));
        }
        if (answers.isEmpty()) {
            throw ApiException.badRequest("Добавьте хотя бы один ответ");
        }
        answerRepository.saveAll(answers);
        invitationService.markCompleted(invitation);
        eventPublisher.publishEvent(new InvitationCompletedEvent(invitation.getId(), survey.getId()));
        return new PublicSurveyDtos.SubmitResponse("Ответы сохранены", survey.getTitle());
    }

    private boolean isEmpty(PublicSurveyDtos.AnswerInput input) {
        if (input == null) {
            return true;
        }
        boolean valueEmpty = input.value() == null || input.value().isBlank();
        boolean valuesEmpty = input.values() == null || input.values().isEmpty();
        return valueEmpty && valuesEmpty;
    }

    private Answer buildAnswer(Invitation invitation, Question question,
                               PublicSurveyDtos.AnswerInput input) {
        Answer answer = new Answer();
        answer.setInvitation(invitation);
        answer.setQuestion(question);
        List<String> options = surveyService.readOptions(question.getOptionsJson());

        switch (question.getType()) {
            case SINGLE_CHOICE -> {
                String value = requireValue(input);
                if (!options.contains(value)) {
                    throw ApiException.badRequest("Недопустимый вариант ответа на вопрос: " + question.getText());
                }
                answer.setValueText(value);
            }
            case MULTIPLE_CHOICE -> {
                List<String> values = input.values() == null ? List.of() : input.values();
                if (values.isEmpty()) {
                    throw ApiException.badRequest("Выберите хотя бы один вариант: " + question.getText());
                }
                if (values.stream().distinct().count() != values.size()) {
                    throw ApiException.badRequest("Варианты ответа не должны повторяться");
                }
                for (String value : values) {
                    if (!options.contains(value)) {
                        throw ApiException.badRequest("Недопустимый вариант ответа на вопрос: " + question.getText());
                    }
                }
                answer.setValueText(writeJson(values));
            }
            case TEXT -> answer.setValueText(requireValue(input).trim());
            case SCALE -> {
                String value = requireValue(input);
                int score;
                try {
                    score = Integer.parseInt(value);
                } catch (NumberFormatException ex) {
                    throw ApiException.badRequest("Оценка должна быть числом от 1 до 10");
                }
                if (score < 1 || score > 10) {
                    throw ApiException.badRequest("Оценка должна быть от 1 до 10");
                }
                answer.setNumericValue((double) score);
                answer.setValueText(String.valueOf(score));
            }
            case YES_NO -> {
                String value = requireValue(input);
                if (!options.contains(value)) {
                    throw ApiException.badRequest("Ответ должен быть «Да» или «Нет»");
                }
                answer.setValueText(value);
            }
            default -> throw ApiException.badRequest("Неподдерживаемый тип вопроса");
        }
        return answer;
    }

    private String requireValue(PublicSurveyDtos.AnswerInput input) {
        if (input.value() == null || input.value().isBlank()) {
            throw ApiException.badRequest("Заполните ответ");
        }
        return input.value();
    }

    private String writeJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (Exception ex) {
            throw ApiException.badRequest("Некорректный ответ");
        }
    }

    public List<String> readMultiValues(String json) {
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
}
