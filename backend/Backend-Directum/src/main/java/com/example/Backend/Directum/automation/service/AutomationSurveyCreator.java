package com.example.Backend.Directum.automation.service;

import com.example.Backend.Directum.automation.domain.EventRule;
import com.example.Backend.Directum.automation.domain.TargetRole;
import com.example.Backend.Directum.automation.repository.EventRuleRepository;
import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.domain.EvaluatorCategory;
import com.example.Backend.Directum.participation.service.InvitationService;
import com.example.Backend.Directum.participation.service.SurveyLaunchService;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.repository.SurveyRepository;
import com.example.Backend.Directum.survey.service.SurveyFactory;
import com.example.Backend.Directum.survey.web.SurveyDtos;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.service.EmployeeDirectory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Транзакционная единица автосоздания опроса.
 * REQUIRES_NEW изолирует сбой одного правила: остальные события продолжают обрабатываться (FR-19).
 */
@Component
public class AutomationSurveyCreator {

    private final EventRuleRepository ruleRepository;
    private final SurveyRepository surveyRepository;
    private final SurveyFactory surveyFactory;
    private final SurveyLaunchService launchService;
    private final EmployeeDirectory employeeDirectory;

    public AutomationSurveyCreator(EventRuleRepository ruleRepository,
                                   SurveyRepository surveyRepository,
                                   SurveyFactory surveyFactory,
                                   SurveyLaunchService launchService,
                                   EmployeeDirectory employeeDirectory) {
        this.ruleRepository = ruleRepository;
        this.surveyRepository = surveyRepository;
        this.surveyFactory = surveyFactory;
        this.launchService = launchService;
        this.employeeDirectory = employeeDirectory;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int createAndLaunch(UUID ruleId, UUID employeeId, String automationKey) {
        if (automationKey != null && surveyRepository.existsByAutomationKey(automationKey)) {
            return 0;
        }
        EventRule rule = ruleRepository.findById(ruleId)
                .orElseThrow(() -> ApiException.notFound("Правило не найдено"));
        if (!rule.isActive()) {
            return 0;
        }
        AppUser employee = employeeDirectory.require(employeeId);
        List<InvitationService.ParticipantSpec> participants = resolveParticipants(rule, employee);
        if (participants.isEmpty()) {
            throw ApiException.badRequest("Не найдены участники для правила «" + rule.getName() + "»");
        }
        Instant now = Instant.now();
        String title = rule.getName() + " — " + employee.getFullName();
        Survey survey = surveyFactory.createFromTemplate(
                rule.getTemplate(),
                rule.getAuthor(),
                title,
                "Опрос создан автоматически по событию " + rule.getEventType(),
                now,
                now.plus(7, ChronoUnit.DAYS),
                30,
                false,
                employee,
                automationKey
        );
        surveyRepository.save(survey);
        AuthenticatedUser actor = new AuthenticatedUser(
                rule.getAuthor().getId(),
                rule.getAuthor().getEmail(),
                rule.getAuthor().getRole()
        );
        launchService.launch(survey.getId(),
                new SurveyDtos.LaunchRequest(toParticipantInputs(participants), true),
                actor);
        return 1;
    }

    private List<InvitationService.ParticipantSpec> resolveParticipants(EventRule rule, AppUser employee) {
        List<InvitationService.ParticipantSpec> participants = new ArrayList<>();
        switch (rule.getTargetRole()) {
            case SELF -> participants.add(new InvitationService.ParticipantSpec(employee.getId(), EvaluatorCategory.SELF));
            case MANAGER -> {
                if (employee.getManager() == null) {
                    throw ApiException.badRequest("У сотрудника «" + employee.getFullName()
                            + "» не указан руководитель");
                }
                participants.add(new InvitationService.ParticipantSpec(
                        employee.getManager().getId(), EvaluatorCategory.MANAGER));
            }
            case MENTOR -> {
                if (employee.getMentor() == null) {
                    throw ApiException.badRequest("У сотрудника «" + employee.getFullName()
                            + "» не указан наставник");
                }
                participants.add(new InvitationService.ParticipantSpec(
                        employee.getMentor().getId(), EvaluatorCategory.PEER));
            }
            case PEER -> {
                if (employee.getDepartment() == null) {
                    throw ApiException.badRequest("У сотрудника «" + employee.getFullName()
                            + "» не указано подразделение");
                }
                employeeDirectory.activeUsers().stream()
                        .filter(user -> user.getDepartment() != null
                                && user.getDepartment().getId().equals(employee.getDepartment().getId()))
                        .filter(user -> !user.getId().equals(employee.getId()))
                        .limit(10)
                        .forEach(user -> participants.add(new InvitationService.ParticipantSpec(
                                user.getId(), EvaluatorCategory.PEER)));
            }
        }
        return participants;
    }

    private List<SurveyDtos.ParticipantInput> toParticipantInputs(
            List<InvitationService.ParticipantSpec> specs) {
        return specs.stream()
                .map(spec -> new SurveyDtos.ParticipantInput(spec.employeeId(), spec.category()))
                .toList();
    }
}
