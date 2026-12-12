package com.example.Backend.Directum.participation.service;

import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.participation.domain.Answer;
import com.example.Backend.Directum.participation.domain.EvaluatorCategory;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.domain.InvitationStatus;
import com.example.Backend.Directum.results.service.ResultDataBuilder;
import com.example.Backend.Directum.survey.domain.Question;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.results.web.ResultDtos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ResultDataBuilderTest {

    private ResultDataBuilder builder;
    private Survey survey;

    @BeforeEach
    void setUp() {
        builder = new ResultDataBuilder(new ObjectMapper());
        survey = new Survey();
        survey.setId(UUID.randomUUID());
        survey.setTitle("Опрос вовлечённости");
        survey.setStatus(SurveyStatus.ACTIVE);
        survey.setStartDate(Instant.now().minusSeconds(3600));
        survey.setEndDate(Instant.now().plusSeconds(3600));
    }

    private Question question(QuestionType type, String optionsJson, int order) {
        Question question = new Question();
        question.setId(UUID.randomUUID());
        question.setText("Вопрос " + order);
        question.setType(type);
        question.setOptionsJson(optionsJson);
        question.setOrderIndex(order);
        survey.addQuestion(question);
        return question;
    }

    private Invitation invitation(EvaluatorCategory category) {
        Invitation invitation = new Invitation();
        invitation.setId(UUID.randomUUID());
        invitation.setSurvey(survey);
        invitation.setEmployee(new AppUser());
        invitation.setEvaluatorCategory(category);
        invitation.setStatus(InvitationStatus.COMPLETED);
        return invitation;
    }

    private Answer answer(Invitation invitation, Question question, String text, Double numeric) {
        Answer answer = new Answer();
        answer.setInvitation(invitation);
        answer.setQuestion(question);
        answer.setValueText(text);
        answer.setNumericValue(numeric);
        return answer;
    }

    @Test
    void buildsDistributionForSingleChoice() {
        Question question = question(QuestionType.SINGLE_CHOICE, "[\"Да\",\"Нет\"]", 0);
        Invitation first = invitation(EvaluatorCategory.PEER);
        Invitation second = invitation(EvaluatorCategory.PEER);
        List<Answer> answers = List.of(
                answer(first, question, "Да", null),
                answer(second, question, "Да", null));

        ResultDtos.SurveyResultDetail detail = builder.build(survey, List.of(first, second), answers);

        assertThat(detail.questions()).hasSize(1);
        assertThat(detail.questions().get(0).distribution())
                .containsEntry("Да", 2L)
                .containsEntry("Нет", 0L);
        assertThat(detail.questions().get(0).answersCount()).isEqualTo(2);
        assertThat(detail.completed()).isEqualTo(2);
        assertThat(detail.invited()).isEqualTo(2);
        assertThat(detail.completionRate()).isEqualTo(100.0);
    }

    @Test
    void calculatesScaleAverage() {
        Question question = question(QuestionType.SCALE, null, 0);
        Invitation first = invitation(EvaluatorCategory.PEER);
        Invitation second = invitation(EvaluatorCategory.PEER);
        Invitation third = invitation(EvaluatorCategory.PEER);
        List<Answer> answers = List.of(
                answer(first, question, "8", 8.0),
                answer(second, question, "6", 6.0),
                answer(third, question, "10", 10.0));

        ResultDtos.SurveyResultDetail detail = builder.build(survey, List.of(first, second, third), answers);

        assertThat(detail.questions().get(0).average()).isEqualTo(8.0);
        assertThat(detail.averageRating()).isEqualTo(8.0);
    }

    @Test
    void supportsMultipleChoiceValues() {
        Question question = question(QuestionType.MULTIPLE_CHOICE, "[\"Спорт\",\"Чтение\"]", 0);
        Invitation first = invitation(EvaluatorCategory.PEER);
        List<Answer> answers = List.of(
                answer(first, question, "[\"Спорт\",\"Чтение\"]", null));

        ResultDtos.SurveyResultDetail detail = builder.build(survey, List.of(first), answers);

        assertThat(detail.questions().get(0).distribution())
                .containsEntry("Спорт", 1L)
                .containsEntry("Чтение", 1L);
    }

    @Test
    void masksRespondentForAnonymousSurvey() {
        survey.setAnonymous(true);
        Question question = question(QuestionType.TEXT, null, 0);
        Invitation first = invitation(EvaluatorCategory.PEER);
        first.getEmployee().setFullName("Иванов Иван");
        List<Answer> answers = List.of(answer(first, question, "Всё отлично", null));

        ResultDtos.SurveyResultDetail detail = builder.build(survey, List.of(first), answers);

        assertThat(detail.questions().get(0).textAnswers()).hasSize(1);
        assertThat(detail.questions().get(0).textAnswers().get(0).respondentName()).isNull();
        assertThat(detail.questions().get(0).textAnswers().get(0).value()).isEqualTo("Всё отлично");
    }

    @Test
    void keepsRespondentForNamedSurvey() {
        Question question = question(QuestionType.TEXT, null, 0);
        Invitation first = invitation(EvaluatorCategory.PEER);
        first.getEmployee().setFullName("Петров Пётр");
        List<Answer> answers = List.of(answer(first, question, "Хорошо", null));

        ResultDtos.SurveyResultDetail detail = builder.build(survey, List.of(first), answers);

        assertThat(detail.questions().get(0).textAnswers().get(0).respondentName()).isEqualTo("Петров Пётр");
    }

    @Test
    void buildsCategoriesFor360Survey() {
        survey.set360(true);
        Question question = question(QuestionType.SCALE, null, 0);
        Invitation peer = invitation(EvaluatorCategory.PEER);
        Invitation manager = invitation(EvaluatorCategory.MANAGER);
        List<Answer> answers = new ArrayList<>();
        answers.add(answer(peer, question, "8", 8.0));
        answers.add(answer(manager, question, "10", 10.0));

        ResultDtos.SurveyResultDetail detail = builder.build(survey, List.of(peer, manager), answers);

        assertThat(detail.categories()).hasSize(2);
        assertThat(detail.categories())
                .extracting(ResultDtos.CategoryResultDto::category)
                .containsExactlyInAnyOrder(EvaluatorCategory.PEER, EvaluatorCategory.MANAGER);
        assertThat(detail.categories())
                .filteredOn(category -> category.category() == EvaluatorCategory.PEER)
                .first()
                .satisfies(category -> {
                    assertThat(category.completed()).isEqualTo(1);
                    assertThat(category.average()).isEqualTo(8.0);
                });
    }

    @Test
    void summaryReusesAggregatedDetail() {
        Question question = question(QuestionType.SCALE, null, 0);
        Invitation first = invitation(EvaluatorCategory.PEER);
        List<Answer> answers = List.of(answer(first, question, "5", 5.0));

        ResultDtos.SurveyResultSummary summary = builder.summary(survey, List.of(first), answers);

        assertThat(summary.title()).isEqualTo("Опрос вовлечённости");
        assertThat(summary.invited()).isEqualTo(1);
        assertThat(summary.completed()).isEqualTo(1);
        assertThat(summary.averageRating()).isEqualTo(5.0);
    }
}
