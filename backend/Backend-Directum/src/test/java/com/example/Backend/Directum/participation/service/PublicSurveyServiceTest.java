package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.example.Backend.Directum.participation.repository.InvitationRepository;
import com.example.Backend.Directum.participation.web.PublicSurveyDtos;
import com.example.Backend.Directum.survey.service.SurveyService;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.Instant;
import java.util.Optional;
import java.util.List;
import static org.mockito.Mockito.*;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PublicSurveyServiceTest {

    private final InvitationRepository repository = mock(InvitationRepository.class);
    private final AnswerService answers = mock(AnswerService.class);
    private final PublicSurveyDtos.SubmitAnswersRequest request =
            new PublicSurveyDtos.SubmitAnswersRequest(List.of());
    private PublicSurveyService service;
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

        when(repository.findByToken("token")).thenReturn(Optional.of(invitation));
        service = new PublicSurveyService(repository, Clock.fixed(now, ZoneOffset.UTC),
                answers, mock(SurveyService.class));
    }

    private void assertForbidden(String token) {
        assertThatThrownBy(() -> service.get(token))
                .isInstanceOfSatisfying(ApiException.class, this::checkStatus);
        assertThatThrownBy(() -> service.submit(token, request))
                .isInstanceOfSatisfying(ApiException.class, this::checkStatus);
        verifyNoInteractions(answers);
    }

    private void checkStatus(ApiException ex) {
        org.assertj.core.api.Assertions.assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void allowsAvailableInvitation() {
        survey.setStartDate(now);
        service.submit("token", request);
        verify(answers).submit(invitation, request);
    }

    @Test
    void rejectsUnresolvedToken() {
        assertForbidden("unknown");
    }

    @Test
    void rejectsAlreadyCompletedInvitation() {
        invitation.setStatus(InvitationStatus.COMPLETED);
        assertForbidden("token");
    }

    @Test
    void rejectsExpiredSurveyStatus() {
        survey.setStatus(SurveyStatus.EXPIRED);
        assertForbidden("token");
    }

    @Test
    void rejectsCompletedSurveyStatus() {
        survey.setStatus(SurveyStatus.COMPLETED);
        assertForbidden("token");
    }

    @Test
    void rejectsDraftSurvey() {
        survey.setStatus(SurveyStatus.DRAFT);
        assertForbidden("token");
    }

    @Test
    void rejectsBeforeStartDate() {
        survey.setStartDate(now.plusSeconds(3600));
        assertForbidden("token");
    }

    @Test
    void rejectsAtAndAfterEndDate() {
        survey.setEndDate(now);
        assertForbidden("token");
        survey.setEndDate(now.minusSeconds(1));
        assertForbidden("token");
    }

    @Test
    void rejectsExpiredInvitation() {
        invitation.setStatus(InvitationStatus.EXPIRED);
        assertForbidden("token");
    }
}
