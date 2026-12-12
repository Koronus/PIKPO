package com.example.Backend.Directum.results.service;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.domain.Answer;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.service.AnswerQueryService;
import com.example.Backend.Directum.participation.service.InvitationQueryService;
import com.example.Backend.Directum.results.web.ResultDtos;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.service.SurveyService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Аналитика и результаты опросов (FR-09, FR-10).
 * Доступ ограничивается стратегией по роли; руководитель видит только своих подчинённых.
 */
@Service
@Transactional(readOnly = true)
public class ResultsService {

    private final SurveyService surveyService;
    private final InvitationQueryService invitationQueryService;
    private final AnswerQueryService answerQueryService;
    private final ResultAccessStrategyResolver strategyResolver;
    private final ResultDataBuilder dataBuilder;

    public ResultsService(SurveyService surveyService,
                          InvitationQueryService invitationQueryService,
                          AnswerQueryService answerQueryService,
                          ResultAccessStrategyResolver strategyResolver,
                          ResultDataBuilder dataBuilder) {
        this.surveyService = surveyService;
        this.invitationQueryService = invitationQueryService;
        this.answerQueryService = answerQueryService;
        this.strategyResolver = strategyResolver;
        this.dataBuilder = dataBuilder;
    }

    public List<ResultDtos.SurveyResultSummary> list(AuthenticatedUser actor) {
        ResultAccessStrategy strategy = strategyResolver.resolve(actor);
        return surveyService.list(actor, null).stream()
                .map(dto -> surveyService.require(dto.id()))
                .filter(survey -> {
                    List<Invitation> invitations = invitationQueryService.bySurvey(survey.getId());
                    return strategy.canAccessSurvey(actor, survey, invitations);
                })
                .map(survey -> {
                    List<Invitation> invitations = visibleInvitations(actor, strategy,
                            invitationQueryService.bySurvey(survey.getId()));
                    return dataBuilder.summary(survey, invitations,
                            answerQueryService.bySurvey(survey.getId()));
                })
                .toList();
    }

    public ResultDtos.SurveyResultDetail detail(UUID surveyId, AuthenticatedUser actor) {
        ResultAccessStrategy strategy = strategyResolver.resolve(actor);
        Survey survey = surveyService.require(surveyId);
        List<Invitation> invitations = invitationQueryService.bySurvey(surveyId);
        if (!strategy.canAccessSurvey(actor, survey, invitations)) {
            throw ApiException.forbidden("Нет доступа к результатам этого опроса");
        }
        List<Invitation> visible = visibleInvitations(actor, strategy, invitations);
        List<Answer> answers = answerQueryService.bySurvey(surveyId);
        return dataBuilder.build(survey, visible, answers);
    }

    private List<Invitation> visibleInvitations(AuthenticatedUser actor,
                                                ResultAccessStrategy strategy,
                                                List<Invitation> invitations) {
        Set<UUID> visibleEmployeeIds = strategy.visibleEmployeeIds(actor);
        if (visibleEmployeeIds == null) {
            return invitations;
        }
        return invitations.stream()
                .filter(invitation -> invitation.getEmployee() != null
                        && visibleEmployeeIds.contains(invitation.getEmployee().getId()))
                .toList();
    }
}
