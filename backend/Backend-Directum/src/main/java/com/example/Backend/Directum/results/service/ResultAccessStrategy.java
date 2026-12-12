package com.example.Backend.Directum.results.service;

import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.survey.domain.Survey;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Strategy определения видимых данных (FR-09, FR-17).
 * HR видит всё, руководитель — только подчинённых.
 */
public interface ResultAccessStrategy {

    boolean supports(com.example.Backend.Directum.common.domain.Role role);

    /**
     * @return null — без ограничений (HR), иначе множество видимых сотрудников.
     */
    Set<UUID> visibleEmployeeIds(AuthenticatedUser actor);

    boolean canAccessSurvey(AuthenticatedUser actor, Survey survey, List<Invitation> invitations);
}
