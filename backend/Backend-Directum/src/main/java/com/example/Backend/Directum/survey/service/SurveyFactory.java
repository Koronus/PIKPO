package com.example.Backend.Directum.survey.service;

import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.survey.domain.Question;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.template.domain.Template;
import com.example.Backend.Directum.template.domain.TemplateQuestion;
import com.example.Backend.Directum.template.service.TemplateService;
import com.example.Backend.Directum.user.domain.AppUser;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Factory Method для создания опроса из шаблона.
 * Используется и ручным сценарием (если нужен), и автоматизацией по событиям (FR-08).
 */
@Service
public class SurveyFactory {

    private final TemplateService templateService;
    private final ObjectMapper objectMapper;

    public SurveyFactory(TemplateService templateService, ObjectMapper objectMapper) {
        this.templateService = templateService;
        this.objectMapper = objectMapper;
    }

    public Survey createFromTemplate(Template template,
                                     AppUser author,
                                     String title,
                                     String description,
                                     Instant startDate,
                                     Instant endDate,
                                     Integer autoDeleteDays,
                                     boolean is360,
                                     AppUser targetEmployee,
                                     String automationKey) {
        if (template == null) {
            throw ApiException.badRequest("Для автосоздания опроса нужен шаблон");
        }
        Survey survey = new Survey();
        survey.setTemplate(template);
        survey.setAuthor(author);
        survey.setTitle(title);
        survey.setDescription(description);
        survey.setStatus(SurveyStatus.READY);
        survey.setStartDate(startDate);
        survey.setEndDate(endDate);
        survey.setAutoDeleteDays(autoDeleteDays);
        survey.setDeleteAfterExport(true);
        survey.set360(is360);
        survey.setTargetEmployee(targetEmployee);
        survey.setAutomationKey(automationKey);
        survey.setCreatedAt(Instant.now());
        List<TemplateQuestion> questions = template.getQuestions().stream()
                .sorted(Comparator.comparingInt(TemplateQuestion::getOrderIndex))
                .toList();
        int order = 0;
        for (TemplateQuestion templateQuestion : questions) {
            Question question = new Question();
            question.setText(templateQuestion.getText());
            question.setType(templateQuestion.getType());
            question.setRequired(templateQuestion.isRequired());
            question.setOrderIndex(order++);
            question.setOptionsJson(templateQuestion.getOptionsJson());
            survey.addQuestion(question);
        }
        return survey;
    }
}
