package com.example.Backend.Directum.survey.service;

import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.survey.domain.Question;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.template.domain.Template;
import com.example.Backend.Directum.template.domain.TemplateQuestion;
import com.example.Backend.Directum.template.service.TemplateService;
import com.example.Backend.Directum.user.domain.AppUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class SurveyFactoryTest {

    private SurveyFactory factory;
    private AppUser author;
    private AppUser target;
    private Instant start;
    private Instant end;

    @BeforeEach
    void setUp() {
        factory = new SurveyFactory(mock(TemplateService.class), new ObjectMapper());
        author = user("HR Специалист", Role.HR);
        target = user("Иванов Иван", Role.EMPLOYEE);
        start = Instant.now().minusSeconds(60);
        end = Instant.now().plusSeconds(3600);
    }

    private AppUser user(String name, Role role) {
        AppUser user = new AppUser();
        user.setFullName(name);
        user.setEmail(name.hashCode() + "@directum.ru");
        user.setRole(role);
        return user;
    }

    private Template templateWithQuestions() {
        Template template = new Template();
        template.setTitle("Адаптация");
        template.addQuestion(question("Как прошла адаптация?", QuestionType.TEXT, null, 1));
        template.addQuestion(question("Оцените наставника", QuestionType.SCALE, null, 0));
        template.addQuestion(question("Рекомендуете компанию?", QuestionType.YES_NO, "[\"Да\",\"Нет\"]", 2));
        return template;
    }

    private TemplateQuestion question(String text, QuestionType type, String options, int order) {
        TemplateQuestion question = new TemplateQuestion();
        question.setText(text);
        question.setType(type);
        question.setOptionsJson(options);
        question.setOrderIndex(order);
        question.setRequired(true);
        return question;
    }

    @Test
    void createsReadySurveyFromTemplateInOrder() {
        Survey survey = factory.createFromTemplate(templateWithQuestions(), author,
                "Адаптация 2026", "Опрос новичков", start, end, 30, true, target, "auto-key-1");

        assertThat(survey.getStatus()).isEqualTo(SurveyStatus.READY);
        assertThat(survey.getTitle()).isEqualTo("Адаптация 2026");
        assertThat(survey.getAuthor()).isEqualTo(author);
        assertThat(survey.getTargetEmployee()).isEqualTo(target);
        assertThat(survey.is360()).isTrue();
        assertThat(survey.isDeleteAfterExport()).isTrue();
        assertThat(survey.getAutoDeleteDays()).isEqualTo(30);
        assertThat(survey.getAutomationKey()).isEqualTo("auto-key-1");
        assertThat(survey.getQuestions()).hasSize(3);
        assertThat(survey.getQuestions())
                .extracting(Question::getOrderIndex)
                .containsExactly(0, 1, 2);
        assertThat(survey.getQuestions().get(0).getType()).isEqualTo(QuestionType.SCALE);
        assertThat(survey.getQuestions().get(2).getOptionsJson()).isEqualTo("[\"Да\",\"Нет\"]");
    }

    @Test
    void rejectsMissingTemplate() {
        assertThatThrownBy(() -> factory.createFromTemplate(null, author, "Опрос", null, start, end,
                null, false, null, null))
                .isInstanceOfSatisfying(ApiException.class,
                        ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void copiesQuestionFlags() {
        Template template = templateWithQuestions();
        template.getQuestions().stream()
                .filter(question -> question.getOrderIndex() == 0)
                .findFirst()
                .orElseThrow()
                .setRequired(false);

        Survey survey = factory.createFromTemplate(template, author, "Опрос", null, start, end,
                null, false, null, null);

        assertThat(survey.getQuestions().get(0).isRequired()).isFalse();
    }
}
