package com.example.Backend.Directum.template.service;

import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.template.domain.Template;
import com.example.Backend.Directum.template.domain.TemplateQuestion;
import com.example.Backend.Directum.template.domain.TemplateStatus;
import com.example.Backend.Directum.template.repository.TemplateRepository;
import com.example.Backend.Directum.template.web.TemplateDtos;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.service.EmployeeDirectory;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class TemplateService {

    private final TemplateRepository templateRepository;
    private final EmployeeDirectory employeeDirectory;
    private final ObjectMapper objectMapper;

    public TemplateService(TemplateRepository templateRepository,
                           EmployeeDirectory employeeDirectory,
                           ObjectMapper objectMapper) {
        this.templateRepository = templateRepository;
        this.employeeDirectory = employeeDirectory;
        this.objectMapper = objectMapper;
    }

    public List<TemplateDtos.TemplateDto> list(boolean includeArchived) {
        List<Template> templates = includeArchived
                ? templateRepository.findAllByOrderByUpdatedAtDesc()
                : templateRepository.findByStatusOrderByTitleAsc(TemplateStatus.ACTIVE);
        return templates.stream().map(this::toDto).toList();
    }

    public TemplateDtos.TemplateDto get(UUID id) {
        return toDto(require(id));
    }

    public Template require(UUID id) {
        return templateRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Шаблон не найден"));
    }

    @Transactional
    public TemplateDtos.TemplateDto create(TemplateDtos.TemplateRequest request, UUID authorId) {
        AppUser author = employeeDirectory.require(authorId);
        Template template = new Template();
        template.setAuthor(author);
        template.setCreatedAt(Instant.now());
        apply(template, request);
        return toDto(templateRepository.save(template));
    }

    @Transactional
    public TemplateDtos.TemplateDto update(UUID id, TemplateDtos.TemplateRequest request) {
        Template template = require(id);
        apply(template, request);
        return toDto(templateRepository.save(template));
    }

    @Transactional
    public TemplateDtos.ArchiveResponse archive(UUID id) {
        Template template = require(id);
        template.setStatus(TemplateStatus.ARCHIVED);
        template.setUpdatedAt(Instant.now());
        templateRepository.save(template);
        return new TemplateDtos.ArchiveResponse(template.getId(), template.getStatus());
    }

    private void apply(Template template, TemplateDtos.TemplateRequest request) {
        if (request.questions() == null || request.questions().isEmpty()) {
            throw ApiException.badRequest("Добавьте хотя бы один вопрос в шаблон");
        }
        template.setTitle(request.title().trim());
        template.setDescription(request.description());
        template.setUpdatedAt(Instant.now());
        template.getQuestions().clear();
        int order = 0;
        for (TemplateDtos.QuestionInput input : request.questions()) {
            validateQuestion(input);
            TemplateQuestion question = new TemplateQuestion();
            question.setText(input.text().trim());
            question.setType(input.type());
            question.setRequired(input.required());
            question.setOrderIndex(order++);
            question.setOptionsJson(writeOptions(input));
            template.addQuestion(question);
        }
    }

    private void validateQuestion(TemplateDtos.QuestionInput input) {
        if (input.text() == null || input.text().isBlank()) {
            throw ApiException.badRequest("Текст вопроса не может быть пустым");
        }
        if (input.type() == null) {
            throw ApiException.badRequest("Укажите тип вопроса");
        }
        if ((input.type() == QuestionType.SINGLE_CHOICE || input.type() == QuestionType.MULTIPLE_CHOICE)
                && (input.options() == null || input.options().stream().filter(o -> o != null && !o.isBlank()).count() < 2)) {
            throw ApiException.badRequest("Для вопроса с выбором нужно минимум два варианта ответа");
        }
    }

    private String writeOptions(TemplateDtos.QuestionInput input) {
        if (input.type() != QuestionType.SINGLE_CHOICE && input.type() != QuestionType.MULTIPLE_CHOICE) {
            return null;
        }
        try {
            List<String> options = input.options().stream()
                    .filter(o -> o != null && !o.isBlank())
                    .map(String::trim)
                    .toList();
            return objectMapper.writeValueAsString(options);
        } catch (Exception ex) {
            throw ApiException.badRequest("Некорректные варианты ответа");
        }
    }

    public List<String> readOptions(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private TemplateDtos.TemplateDto toDto(Template template) {
        List<TemplateDtos.QuestionDto> questions = new ArrayList<>();
        for (TemplateQuestion question : template.getQuestions()) {
            questions.add(new TemplateDtos.QuestionDto(
                    question.getId(),
                    question.getText(),
                    question.getType(),
                    readOptions(question.getOptionsJson()),
                    question.isRequired(),
                    question.getOrderIndex()
            ));
        }
        questions.sort(java.util.Comparator.comparingInt(TemplateDtos.QuestionDto::orderIndex));
        return new TemplateDtos.TemplateDto(
                template.getId(),
                template.getTitle(),
                template.getDescription(),
                template.getAuthor() == null ? null : template.getAuthor().getFullName(),
                template.getStatus(),
                questions.size(),
                template.getUpdatedAt(),
                questions
        );
    }
}
