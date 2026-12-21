package com.example.Backend.Directum.participation.web;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.participation.service.InvitationQueryService;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.service.SurveyAccessPolicy;
import com.example.Backend.Directum.survey.service.SurveyService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/surveys")
@Transactional(readOnly = true)
public class InvitationController {

    private final InvitationQueryService invitationQueryService;
    private final SurveyService surveyService;
    private final SurveyAccessPolicy accessPolicy;

    public InvitationController(InvitationQueryService invitationQueryService,
                                SurveyService surveyService,
                                SurveyAccessPolicy accessPolicy) {
        this.invitationQueryService = invitationQueryService;
        this.surveyService = surveyService;
        this.accessPolicy = accessPolicy;
    }

    @GetMapping("/{id}/invitations")
    public List<InvitationDto> bySurvey(@PathVariable UUID id,
                                        @AuthenticationPrincipal AuthenticatedUser user) {
        Survey survey = surveyService.require(id);
        boolean allowed = user.role() == Role.EMPLOYEE
                ? accessPolicy.canManage(user, survey)
                : accessPolicy.canView(user, survey);
        if (!allowed) {
            throw ApiException.forbidden("Нет доступа к приглашениям этого опроса");
        }
        return invitationQueryService.bySurvey(id).stream().map(InvitationDto::from).toList();
    }

    @GetMapping("/my-history")
    public List<MyInvitationDto> myHistory(@AuthenticationPrincipal AuthenticatedUser user) {
        return invitationQueryService.byEmployee(user.id()).stream()
                .map(MyInvitationDto::from)
                .toList();
    }

    public record InvitationDto(
            UUID id,
            UUID employeeId,
            String employeeName,
            String email,
            String token,
            InvitationStatus status,
            String evaluatorCategory,
            Instant invitedAt,
            Instant sentAt,
            Instant remindedAt,
            Instant completedAt
    ) {
        static InvitationDto from(Invitation invitation) {
            return new InvitationDto(
                    invitation.getId(),
                    invitation.getEmployee().getId(),
                    invitation.getEmployee().getFullName(),
                    invitation.getEmployee().getEmail(),
                    invitation.getToken(),
                    invitation.getStatus(),
                    invitation.getEvaluatorCategory() == null ? null : invitation.getEvaluatorCategory().name(),
                    invitation.getInvitedAt(),
                    invitation.getSentAt(),
                    invitation.getRemindedAt(),
                    invitation.getCompletedAt()
            );
        }
    }

    public record MyInvitationDto(
            UUID invitationId,
            UUID surveyId,
            String surveyTitle,
            String token,
            InvitationStatus status,
            Instant endDate,
            Instant completedAt
    ) {
        static MyInvitationDto from(Invitation invitation) {
            return new MyInvitationDto(
                    invitation.getId(),
                    invitation.getSurvey().getId(),
                    invitation.getSurvey().getTitle(),
                    invitation.getToken(),
                    invitation.getStatus(),
                    invitation.getSurvey().getEndDate(),
                    invitation.getCompletedAt()
            );
        }
    }
}
