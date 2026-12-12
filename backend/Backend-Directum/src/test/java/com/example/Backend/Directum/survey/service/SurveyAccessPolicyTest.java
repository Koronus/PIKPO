package com.example.Backend.Directum.survey.service;

import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.service.InvitationQueryService;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.service.EmployeeDirectory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SurveyAccessPolicyTest {

    private EmployeeDirectory employeeDirectory;
    private InvitationQueryService invitationQueryService;
    private SurveyAccessPolicy policy;

    private UUID surveyId;
    private Survey survey;

    @BeforeEach
    void setUp() {
        employeeDirectory = mock(EmployeeDirectory.class);
        invitationQueryService = mock(InvitationQueryService.class);
        policy = new SurveyAccessPolicy(employeeDirectory, invitationQueryService);

        surveyId = UUID.randomUUID();
        survey = new Survey();
        survey.setId(surveyId);
    }

    private AppUser user(UUID id, Role role) {
        AppUser user = new AppUser();
        user.setId(id);
        user.setRole(role);
        user.setFullName("Тестовый пользователь");
        user.setEmail(id + "@directum.ru");
        return user;
    }

    private AuthenticatedUser actor(AppUser user) {
        return new AuthenticatedUser(user.getId(), user.getEmail(), user.getRole());
    }

    @Test
    void hrCanViewAnySurvey() {
        assertThat(policy.canView(actor(user(UUID.randomUUID(), Role.HR)), survey)).isTrue();
    }

    @Test
    void managerCanViewOwnSurvey() {
        AppUser manager = user(UUID.randomUUID(), Role.MANAGER);
        survey.setAuthor(manager);

        assertThat(policy.canView(actor(manager), survey)).isTrue();
    }

    @Test
    void managerCanViewSurveyWhereTargetEmployee() {
        AppUser manager = user(UUID.randomUUID(), Role.MANAGER);
        survey.setTargetEmployee(manager);

        assertThat(policy.canView(actor(manager), survey)).isTrue();
    }

    @Test
    void managerCanViewSurveyWithSubordinateParticipant() {
        AppUser manager = user(UUID.randomUUID(), Role.MANAGER);
        UUID subordinateId = UUID.randomUUID();
        when(employeeDirectory.subordinateIds(manager.getId())).thenReturn(Set.of(subordinateId));
        when(invitationQueryService.employeeIds(surveyId)).thenReturn(Set.of(subordinateId));

        assertThat(policy.canView(actor(manager), survey)).isTrue();
    }

    @Test
    void managerCannotViewUnrelatedSurvey() {
        AppUser manager = user(UUID.randomUUID(), Role.MANAGER);
        when(employeeDirectory.subordinateIds(manager.getId())).thenReturn(Set.of(UUID.randomUUID()));
        when(invitationQueryService.employeeIds(surveyId)).thenReturn(Set.of(UUID.randomUUID()));

        assertThat(policy.canView(actor(manager), survey)).isFalse();
    }

    @Test
    void employeeCanViewOnlyInvitedSurvey() {
        AppUser employee = user(UUID.randomUUID(), Role.EMPLOYEE);
        when(invitationQueryService.hasInvitationFor(surveyId, employee.getId())).thenReturn(true);
        assertThat(policy.canView(actor(employee), survey)).isTrue();

        when(invitationQueryService.hasInvitationFor(surveyId, employee.getId())).thenReturn(false);
        assertThat(policy.canView(actor(employee), survey)).isFalse();
    }

    @Test
    void onlyHrAndAuthorCanManageSurvey() {
        AppUser hr = user(UUID.randomUUID(), Role.HR);
        AppUser author = user(UUID.randomUUID(), Role.MANAGER);
        AppUser otherManager = user(UUID.randomUUID(), Role.MANAGER);
        survey.setAuthor(author);

        assertThat(policy.canManage(actor(hr), survey)).isTrue();
        assertThat(policy.canManage(actor(author), survey)).isTrue();
        assertThat(policy.canManage(actor(otherManager), survey)).isFalse();
    }

    @Test
    void employeeDataVisibleToSelfHrAndOwnManager() {
        AppUser manager = user(UUID.randomUUID(), Role.MANAGER);
        AppUser employee = user(UUID.randomUUID(), Role.EMPLOYEE);
        when(employeeDirectory.subordinateIds(manager.getId())).thenReturn(Set.of(employee.getId()));

        assertThat(policy.canViewEmployeeData(actor(user(UUID.randomUUID(), Role.HR)), employee.getId())).isTrue();
        assertThat(policy.canViewEmployeeData(actor(employee), employee.getId())).isTrue();
        assertThat(policy.canViewEmployeeData(actor(manager), employee.getId())).isTrue();
        assertThat(policy.canViewEmployeeData(actor(user(UUID.randomUUID(), Role.MANAGER)), employee.getId())).isFalse();
    }

    @Test
    void anonymousActorCannotViewAnything() {
        assertThat(policy.canView(null, survey)).isFalse();
        assertThat(policy.canManage(null, survey)).isFalse();
        assertThat(policy.canViewEmployeeData(null, UUID.randomUUID())).isFalse();
    }
}
