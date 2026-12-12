package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InvitationChecksTest {

    private InvitationCheck chain;
    private Survey survey;
    private Invitation invitation;
    private Instant now;

    @BeforeEach
    void setUp() {
        now = Instant.now();
        survey = new Survey();
        survey.setStatus(SurveyStatus.ACTIVE);
        survey.setStartDate(now.minusSeconds(3600));
        survey.setEndDate(now.plusSeconds(3600));

        invitation = new Invitation();
        invitation.setSurvey(survey);
        invitation.setStatus(InvitationStatus.INVITED);

        InvitationCheck tokenResolved = new InvitationChecks.TokenResolvedCheck();
        InvitationCheck notCompleted = new InvitationChecks.NotCompletedCheck();
        InvitationCheck surveyState = new InvitationChecks.SurveyStateCheck();
        InvitationCheck startDate = new InvitationChecks.StartDateCheck();
        InvitationCheck deadline = new InvitationChecks.DeadlineCheck();
        tokenResolved.setNext(notCompleted)
                .setNext(surveyState)
                .setNext(startDate)
                .setNext(deadline);
        chain = tokenResolved;
    }

    private InvitationContext context() {
        return new InvitationContext("token", invitation, now);
    }

    private void assertForbidden(InvitationContext context) {
        assertThatThrownBy(() -> chain.check(context))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> org.assertj.core.api.Assertions.assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void allowsAvailableInvitation() {
        assertThatCode(() -> chain.check(context())).doesNotThrowAnyException();
    }

    @Test
    void rejectsUnresolvedToken() {
        assertForbidden(new InvitationContext("unknown", null, now));
    }

    @Test
    void rejectsAlreadyCompletedInvitation() {
        invitation.setStatus(InvitationStatus.COMPLETED);
        assertForbidden(context());
    }

    @Test
    void rejectsExpiredSurveyStatus() {
        survey.setStatus(SurveyStatus.EXPIRED);
        assertForbidden(context());
    }

    @Test
    void rejectsCompletedSurveyStatus() {
        survey.setStatus(SurveyStatus.COMPLETED);
        assertForbidden(context());
    }

    @Test
    void rejectsDraftSurvey() {
        survey.setStatus(SurveyStatus.DRAFT);
        assertForbidden(context());
    }

    @Test
    void rejectsBeforeStartDate() {
        survey.setStartDate(now.plusSeconds(3600));
        assertForbidden(context());
    }

    @Test
    void rejectsAfterEndDate() {
        survey.setEndDate(now.minusSeconds(1));
        assertForbidden(context());
    }

    @Test
    void rejectsExpiredInvitation() {
        invitation.setStatus(InvitationStatus.EXPIRED);
        assertForbidden(context());
    }
}
