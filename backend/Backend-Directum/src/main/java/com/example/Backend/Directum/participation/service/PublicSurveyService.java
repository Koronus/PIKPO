package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.web.PublicSurveyDtos;
import com.example.Backend.Directum.survey.domain.Question;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.service.SurveyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PublicSurveyService {

    private final InvitationAccessService accessService;
    private final AnswerService answerService;
    private final SurveyService surveyService;

    public PublicSurveyService(InvitationAccessService accessService,
                               AnswerService answerService,
                               SurveyService surveyService) {
        this.accessService = accessService;
        this.answerService = answerService;
        this.surveyService = surveyService;
    }

    @Transactional(readOnly = true)
    public PublicSurveyDtos.PublicSurveyDto get(String token) {
        Invitation invitation = accessService.requireAvailable(token);
        Survey survey = invitation.getSurvey();
        List<PublicSurveyDtos.PublicQuestionDto> questions = survey.getQuestions().stream()
                .sorted(java.util.Comparator.comparingInt(Question::getOrderIndex))
                .map(question -> new PublicSurveyDtos.PublicQuestionDto(
                        question.getId(),
                        question.getText(),
                        question.getType(),
                        surveyService.readOptions(question.getOptionsJson()),
                        question.isRequired()))
                .toList();
        return new PublicSurveyDtos.PublicSurveyDto(
                survey.getId(),
                invitation.getId(),
                survey.getTitle(),
                survey.getDescription(),
                survey.getStartDate(),
                survey.getEndDate(),
                survey.isAnonymous(),
                invitation.getEmployee().getFullName(),
                questions
        );
    }

    /**
     * Важно: метод должен выполняться в read-write транзакции. Если повесить
     * readOnly на весь сервис, Hibernate переводит общий transaction в
     * FlushMode.MANUAL и ответы/статус приглашения молча не сохраняются.
     */
    @Transactional
    public PublicSurveyDtos.SubmitResponse submit(String token,
                                                  PublicSurveyDtos.SubmitAnswersRequest request) {
        return answerService.submit(token, request);
    }
}
