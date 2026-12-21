package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.common.audit.AuditService;
import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.domain.EvaluatorCategory;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.survey.repository.SurveyRepository;
import com.example.Backend.Directum.survey.service.SurveyAccessPolicy;
import com.example.Backend.Directum.survey.web.SurveyDtos;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.service.EmployeeDirectory;
import com.example.Backend.Directum.common.config.ApplicationEvents;
import com.example.Backend.Directum.common.events.Subject;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Рассылка выполняется после коммита через событие SurveyLaunchedEvent.
 */
@Service
public class SurveyLaunchService {

    private final SurveyRepository surveyRepository;
    private final SurveyAccessPolicy accessPolicy;
    private final EmployeeDirectory employeeDirectory;
    private final InvitationService invitationService;
    private final AuditService auditService;
    private final Subject<SurveyLaunchedEvent> eventPublisher;

    public SurveyLaunchService(SurveyRepository surveyRepository,
                               SurveyAccessPolicy accessPolicy,
                               EmployeeDirectory employeeDirectory,
                               InvitationService invitationService,
                               AuditService auditService,
                               ApplicationEvents events) {
        this.surveyRepository = surveyRepository;
        this.accessPolicy = accessPolicy;
        this.employeeDirectory = employeeDirectory;
        this.invitationService = invitationService;
        this.auditService = auditService;
        this.eventPublisher = events.observers.launchEvents;
    }

    @Transactional
    public SurveyDtos.LaunchResponse launch(UUID surveyId,
                                            SurveyDtos.LaunchRequest request,
                                            AuthenticatedUser actor) {
        Survey survey = surveyRepository.findById(surveyId)
                .orElseThrow(() -> ApiException.notFound("Опрос не найден"));
        if (!accessPolicy.canManage(actor, survey)) {
            throw ApiException.forbidden("Недостаточно прав для запуска опроса");
        }
        if (survey.getStatus() != SurveyStatus.DRAFT && survey.getStatus() != SurveyStatus.READY) {
            throw ApiException.conflict("Опрос можно запустить только из статуса DRAFT или READY");
        }
        if (survey.getQuestions().isEmpty()) {
            throw ApiException.badRequest("В опросе нет вопросов");
        }
        if (survey.getEndDate() == null) {
            throw ApiException.badRequest("Укажите дату окончания опроса");
        }
        List<SurveyDtos.ParticipantInput> requested = request == null || request.participants() == null
                ? List.of() : request.participants();
        if (actor.role() == Role.EMPLOYEE && requested.isEmpty()) {
            throw ApiException.badRequest("Выберите хотя бы одного участника");
        }
        List<InvitationService.ParticipantSpec> specs = resolveParticipants(survey, requested);
        if (specs.isEmpty()) {
            throw ApiException.badRequest("Не выбрано ни одного участника");
        }

        Instant now = Instant.now();
        survey.setStatus(SurveyStatus.ACTIVE);
        survey.setLaunchedAt(now);
        if (survey.getStartDate() == null || survey.getStartDate().isAfter(now)) {
            survey.setStartDate(now);
        }
        surveyRepository.save(survey);

        List<Invitation> invitations = invitationService.createForSurvey(survey, specs);
        boolean sendEmails = request == null || request.sendEmails() == null || request.sendEmails();
        eventPublisher.publish(new SurveyLaunchedEvent(
                survey.getId(),
                invitations.stream().map(Invitation::getId).toList(),
                sendEmails
        ));
        auditService.record("SURVEY_LAUNCHED", "SURVEY", survey.getId().toString(),
                "invitations=" + invitations.size() + ", emails=" + sendEmails);
        return new SurveyDtos.LaunchResponse(survey.getId(), survey.getStatus(),
                invitations.size(), sendEmails);
    }

    private List<InvitationService.ParticipantSpec> resolveParticipants(
            Survey survey, List<SurveyDtos.ParticipantInput> requested) {
        List<InvitationService.ParticipantSpec> specs = new ArrayList<>();
        if (!requested.isEmpty()) {
            for (SurveyDtos.ParticipantInput input : requested) {
                EvaluatorCategory category = input.category();
                if (survey.is360() && category == null) {
                    category = inferCategory(survey, input.employeeId());
                }
                specs.add(new InvitationService.ParticipantSpec(input.employeeId(), category));
            }
            return specs;
        }
        if (survey.is360()) {
            throw ApiException.badRequest("Для опроса 360 выберите круг оценивающих");
        }
        List<AppUser> employees = employeeDirectory.activeUsers();
        for (AppUser employee : employees) {
            if (employee.getId().equals(survey.getAuthor().getId())) {
                continue;
            }
            specs.add(new InvitationService.ParticipantSpec(employee.getId(), null));
        }
        return specs;
    }

    private EvaluatorCategory inferCategory(Survey survey, UUID employeeId) {
        if (survey.getTargetEmployee() != null && survey.getTargetEmployee().getId().equals(employeeId)) {
            return EvaluatorCategory.SELF;
        }
        if (survey.getTargetEmployee() != null && survey.getTargetEmployee().getManager() != null
                && survey.getTargetEmployee().getManager().getId().equals(employeeId)) {
            return EvaluatorCategory.MANAGER;
        }
        return EvaluatorCategory.PEER;
    }
}
