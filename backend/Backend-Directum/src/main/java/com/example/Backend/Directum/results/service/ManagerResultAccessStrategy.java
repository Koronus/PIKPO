package com.example.Backend.Directum.results.service;

import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.user.service.EmployeeDirectory;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public class ManagerResultAccessStrategy implements ResultAccessStrategy {

    private final EmployeeDirectory employeeDirectory;

    public ManagerResultAccessStrategy(EmployeeDirectory employeeDirectory) {
        this.employeeDirectory = employeeDirectory;
    }

    @Override
    public boolean supports(Role role) {
        return role == Role.MANAGER;
    }

    @Override
    public Set<UUID> visibleEmployeeIds(AuthenticatedUser actor) {
        return employeeDirectory.subordinateIds(actor.id());
    }

    @Override
    public boolean canAccessSurvey(AuthenticatedUser actor, Survey survey, List<Invitation> invitations) {
        if (survey.getAuthor() != null && survey.getAuthor().getId().equals(actor.id())) {
            return true;
        }
        if (survey.getTargetEmployee() != null && survey.getTargetEmployee().getId().equals(actor.id())) {
            return true;
        }
        Set<UUID> subordinates = visibleEmployeeIds(actor);
        return invitations.stream()
                .anyMatch(invitation -> invitation.getEmployee() != null
                        && subordinates.contains(invitation.getEmployee().getId()));
    }
}
