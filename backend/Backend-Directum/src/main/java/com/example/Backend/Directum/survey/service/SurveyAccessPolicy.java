package com.example.Backend.Directum.survey.service;

import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.service.InvitationQueryService;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.user.service.EmployeeDirectory;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.UUID;

/**
 * Правила видимости опросов (FR-09, FR-17).
 * HR видит всё; руководитель — опросы, где есть его подчинённые; сотрудник — свои приглашения.
 */
@Service
public class SurveyAccessPolicy {

    private final EmployeeDirectory employeeDirectory;
    private final InvitationQueryService invitationQueryService;

    public SurveyAccessPolicy(EmployeeDirectory employeeDirectory,
                              InvitationQueryService invitationQueryService) {
        this.employeeDirectory = employeeDirectory;
        this.invitationQueryService = invitationQueryService;
    }

    public boolean canView(AuthenticatedUser actor, Survey survey) {
        if (actor == null) {
            return false;
        }
        if (actor.role() == Role.HR) {
            return true;
        }
        if (actor.role() == Role.MANAGER) {
            if (survey.getAuthor() != null && survey.getAuthor().getId().equals(actor.id())) {
                return true;
            }
            if (survey.getTargetEmployee() != null && survey.getTargetEmployee().getId().equals(actor.id())) {
                return true;
            }
            Set<UUID> subordinates = employeeDirectory.subordinateIds(actor.id());
            return invitationQueryService.employeeIds(survey.getId()).stream().anyMatch(subordinates::contains);
        }
        return invitationQueryService.hasInvitationFor(survey.getId(), actor.id());
    }

    public boolean canManage(AuthenticatedUser actor, Survey survey) {
        if (actor == null) {
            return false;
        }
        if (actor.role() == Role.HR) {
            return true;
        }
        return actor.role() == Role.MANAGER
                && survey.getAuthor() != null
                && survey.getAuthor().getId().equals(actor.id());
    }

    public boolean canViewEmployeeData(AuthenticatedUser actor, UUID employeeId) {
        if (actor == null) {
            return false;
        }
        if (actor.role() == Role.HR || actor.id().equals(employeeId)) {
            return true;
        }
        return actor.role() == Role.MANAGER && employeeDirectory.subordinateIds(actor.id()).contains(employeeId);
    }
}
