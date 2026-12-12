package com.example.Backend.Directum.results.service;

import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.survey.domain.Survey;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public class HrResultAccessStrategy implements ResultAccessStrategy {

    @Override
    public boolean supports(Role role) {
        return role == Role.HR;
    }

    @Override
    public Set<UUID> visibleEmployeeIds(AuthenticatedUser actor) {
        return null;
    }

    @Override
    public boolean canAccessSurvey(AuthenticatedUser actor, Survey survey, List<Invitation> invitations) {
        return true;
    }
}
