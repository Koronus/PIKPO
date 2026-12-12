package com.example.Backend.Directum.results.service;

import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.domain.Answer;
import com.example.Backend.Directum.participation.domain.EvaluatorCategory;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.participation.repository.AnswerRepository;
import com.example.Backend.Directum.participation.repository.InvitationRepository;
import com.example.Backend.Directum.results.web.ResultDtos;
import com.example.Backend.Directum.survey.domain.Question;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.survey.repository.SurveyRepository;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.repository.AppUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * FR-11: физическое удаление опроса и связанных данных после успешной
 * генерации файла. Проверяется на реальной H2-БД, без моков.
 */
@SpringBootTest
class ResultExportDeleteIntegrationTest {

    @Autowired
    private ResultExportService exportService;

    @Autowired
    private SurveyRepository surveyRepository;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private InvitationRepository invitationRepository;

    @Autowired
    private AnswerRepository answerRepository;

    private UUID surveyId;

    @AfterEach
    void cleanUp() {
        if (surveyId != null) {
            surveyRepository.findById(surveyId).ifPresent(surveyRepository::delete);
        }
    }

    @Test
    void deletesSurveyAnswersAndInvitationsAfterSuccessfulExport() {
        AppUser author = userRepository.findByEmailIgnoreCase("hr@directum.ru").orElseThrow();
        AppUser employee = userRepository.findByEmailIgnoreCase("ivanov@directum.ru").orElseThrow();

        Survey survey = new Survey();
        survey.setTitle("Экспорт с удалением " + System.nanoTime());
        survey.setStatus(SurveyStatus.ACTIVE);
        survey.setAuthor(author);
        survey.setStartDate(Instant.now().minusSeconds(3600));
        survey.setEndDate(Instant.now().plusSeconds(3600));
        survey.setDeleteAfterExport(true);
        survey.setAnonymous(false);

        Question question = new Question();
        question.setText("Оцените условия");
        question.setType(QuestionType.SCALE);
        question.setRequired(true);
        question.setOrderIndex(0);
        survey.addQuestion(question);

        survey = surveyRepository.saveAndFlush(survey);
        surveyId = survey.getId();

        Invitation invitation = new Invitation();
        invitation.setSurvey(survey);
        invitation.setEmployee(employee);
        invitation.setToken(UUID.randomUUID().toString().replace("-", ""));
        invitation.setStatus(InvitationStatus.COMPLETED);
        invitation.setEvaluatorCategory(EvaluatorCategory.PEER);
        invitation.setInvitedAt(Instant.now().minusSeconds(600));
        invitation.setCompletedAt(Instant.now().minusSeconds(300));
        invitation = invitationRepository.saveAndFlush(invitation);

        Answer answer = new Answer();
        answer.setInvitation(invitation);
        answer.setQuestion(question);
        answer.setValueText("8");
        answer.setNumericValue(8.0);
        answerRepository.saveAndFlush(answer);

        AuthenticatedUser actor = new AuthenticatedUser(author.getId(), author.getEmail(), Role.HR);

        ResultDtos.ExportFile file = exportService.export(
                surveyId, ResultDtos.ReportFormat.DOCX, true, actor);

        assertThat(file.content()).isNotEmpty();
        assertThat(new String(file.content(), 0, 2, StandardCharsets.ISO_8859_1)).isEqualTo("PK");
        assertThat(surveyRepository.findById(surveyId)).isEmpty();
        assertThat(invitationRepository.countBySurveyId(surveyId)).isZero();
        assertThat(answerRepository.countByInvitationSurveyId(surveyId)).isZero();
        surveyId = null;
    }
}
