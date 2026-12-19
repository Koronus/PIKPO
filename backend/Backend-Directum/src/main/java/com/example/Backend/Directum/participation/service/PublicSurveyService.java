package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.participation.repository.InvitationRepository;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.participation.web.PublicSurveyDtos;
import com.example.Backend.Directum.survey.domain.Question;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.service.SurveyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

@Service
public class PublicSurveyService {

    private final InvitationRepository invitationRepository;
    private final Clock clock;
    private final AnswerService answerService;
    private final SurveyService surveyService;

    public PublicSurveyService(InvitationRepository invitationRepository,
                               Clock clock,
                               AnswerService answerService,
                               SurveyService surveyService) {
        this.invitationRepository = invitationRepository;
        this.clock = clock;
        this.answerService = answerService;
        this.surveyService = surveyService;
    }

    @Transactional(readOnly = true)
    public PublicSurveyDtos.PublicSurveyDto get(String token) {
        Invitation invitation = requireAvailable(token);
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

    @Transactional
    public PublicSurveyDtos.SubmitResponse submit(String token,
                                                  PublicSurveyDtos.SubmitAnswersRequest request) {
        return answerService.submit(requireAvailable(token), request);
    }

    private Invitation requireAvailable(String token) {
        Invitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> ApiException.forbidden("Ссылка недействительна"));
        if (invitation.getStatus() == InvitationStatus.COMPLETED) {
            throw ApiException.forbidden("Вы уже прошли опрос");
        }
        Survey survey = invitation.getSurvey();
        if (survey == null) {
            throw ApiException.forbidden("Ссылка недействительна");
        }
        Instant now = clock.instant();
        if (survey.getStatus() == SurveyStatus.EXPIRED || survey.getStatus() == SurveyStatus.COMPLETED
                || !now.isBefore(survey.getEndDate())) {
            throw ApiException.forbidden("Срок прохождения опроса истёк");
        }
        if (survey.getStatus() != SurveyStatus.ACTIVE) {
            throw ApiException.forbidden("Опрос недоступен для прохождения");
        }
        if (survey.getStartDate() != null && now.isBefore(survey.getStartDate())) {
            throw ApiException.forbidden("Опрос ещё не начался");
        }
        if (invitation.getStatus() == InvitationStatus.EXPIRED) {
            throw ApiException.forbidden("Срок прохождения опроса истёк");
        }
        return invitation;
    }
}
