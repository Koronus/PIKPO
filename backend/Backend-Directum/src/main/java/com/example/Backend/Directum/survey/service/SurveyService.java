package com.example.Backend.Directum.survey.service;

import com.example.Backend.Directum.common.audit.AuditService;
import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.participation.service.InvitationQueryService;
import com.example.Backend.Directum.survey.domain.Question;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.survey.repository.SurveyRepository;
import com.example.Backend.Directum.survey.web.SurveyDtos;
import com.example.Backend.Directum.template.domain.Template;
import com.example.Backend.Directum.template.domain.TemplateQuestion;
import com.example.Backend.Directum.template.domain.TemplateStatus;
import com.example.Backend.Directum.template.service.TemplateService;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.service.EmployeeDirectory;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Управление опросами и шаблонами на уровне survey-модуля (FR-02, FR-03, FR-20).
 */
@Service
@Transactional(readOnly = true)
public class SurveyService {

    private final SurveyRepository surveyRepository;
    private final TemplateService templateService;
    private final EmployeeDirectory employeeDirectory;
    private final InvitationQueryService invitationQueryService;
    private final SurveyAccessPolicy accessPolicy;
    private final SurveyDeletionService deletionService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    public SurveyService(SurveyRepository surveyRepository,
                         TemplateService templateService,
                         EmployeeDirectory employeeDirectory,
                         InvitationQueryService invitationQueryService,
                         SurveyAccessPolicy accessPolicy,
                         SurveyDeletionService deletionService,
                         AuditService auditService,
                         ObjectMapper objectMapper) {
        this.surveyRepository = surveyRepository;
        this.templateService = templateService;
        this.employeeDirectory = employeeDirectory;
        this.invitationQueryService = invitationQueryService;
        this.accessPolicy = accessPolicy;
        this.deletionService = deletionService;
        this.auditService = auditService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public SurveyDtos.SurveyDto create(SurveyDtos.CreateSurveyRequest request, AuthenticatedUser actor) {
        validateTitle(request.title());
        validateDates(request.startDate(), request.endDate());
        SurveyStatus status = request.status() == null ? SurveyStatus.DRAFT : request.status();
        if (status != SurveyStatus.DRAFT && status != SurveyStatus.READY) {
            throw ApiException.badRequest("Новый опрос может быть только в статусе DRAFT или READY");
        }
        if (request.autoDeleteDays() != null && request.autoDeleteDays() < 0) {
            throw ApiException.badRequest("Срок автоудаления не может быть отрицательным");
        }
        AppUser author = employeeDirectory.require(actor.id());
        Survey survey = new Survey();
        survey.setAuthor(author);
        survey.setTitle(request.title().trim());
        survey.setDescription(request.description());
        survey.setStartDate(request.startDate());
        survey.setEndDate(request.endDate());
        survey.setStatus(status);
        survey.setAutoDeleteDays(request.autoDeleteDays());
        survey.setDeleteAfterExport(request.deleteAfterExport() == null || request.deleteAfterExport());
        survey.setAnonymous(request.anonymous());
        survey.set360(request.is360());
        survey.setCreatedAt(Instant.now());

        if (request.templateId() != null) {
            Template template = templateService.require(request.templateId());
            if (template.getStatus() == TemplateStatus.ARCHIVED) {
                throw ApiException.badRequest("Нельзя использовать архивный шаблон");
            }
            survey.setTemplate(template);
        }
        List<SurveyDtos.QuestionInput> inputs = resolveQuestionInputs(request);
        if (status == SurveyStatus.READY && inputs.isEmpty()) {
            throw ApiException.badRequest("Для готового опроса добавьте хотя бы один вопрос");
        }
        applyQuestions(survey, inputs);

        if (request.is360()) {
            if (request.targetEmployeeId() == null) {
                throw ApiException.badRequest("Для опроса 360 укажите оцениваемого сотрудника");
            }
            survey.setTargetEmployee(employeeDirectory.require(request.targetEmployeeId()));
        }
        surveyRepository.save(survey);
        auditService.record("SURVEY_CREATED", "SURVEY", survey.getId().toString(),
                "status=" + survey.getStatus());
        return toDto(survey);
    }

    @Transactional
    public SurveyDtos.SurveyDto update(UUID id, SurveyDtos.UpdateSurveyRequest request,
                                       AuthenticatedUser actor) {
        Survey survey = require(id);
        if (!accessPolicy.canManage(actor, survey)) {
            throw ApiException.forbidden("Недостаточно прав для редактирования опроса");
        }
        if (survey.getStatus() != SurveyStatus.DRAFT && survey.getStatus() != SurveyStatus.READY) {
            throw ApiException.conflict("Редактировать можно только черновик или готовый опрос");
        }
        if (invitationQueryService.invitedCount(id) > 0) {
            throw ApiException.conflict("Опрос уже разослан, редактирование структуры запрещено");
        }
        validateTitle(request.title());
        if (request.startDate() != null && request.endDate() != null) {
            validateDates(request.startDate(), request.endDate());
        }
        survey.setTitle(request.title().trim());
        survey.setDescription(request.description());
        if (request.startDate() != null) {
            survey.setStartDate(request.startDate());
        }
        if (request.endDate() != null) {
            survey.setEndDate(request.endDate());
        }
        if (request.autoDeleteDays() != null) {
            survey.setAutoDeleteDays(request.autoDeleteDays());
        }
        if (request.deleteAfterExport() != null) {
            survey.setDeleteAfterExport(request.deleteAfterExport());
        }
        if (request.anonymous() != null) {
            survey.setAnonymous(request.anonymous());
        }
        if (request.is360() != null) {
            survey.set360(request.is360());
            if (request.is360()) {
                if (request.targetEmployeeId() == null && survey.getTargetEmployee() == null) {
                    throw ApiException.badRequest("Для опроса 360 укажите оцениваемого сотрудника");
                }
                if (request.targetEmployeeId() != null) {
                    survey.setTargetEmployee(employeeDirectory.require(request.targetEmployeeId()));
                }
            }
        }
        if (request.questions() != null) {
            survey.getQuestions().clear();
            applyQuestions(survey, request.questions());
        }
        surveyRepository.save(survey);
        auditService.record("SURVEY_UPDATED", "SURVEY", survey.getId().toString(), "status=" + survey.getStatus());
        return toDto(survey);
    }

    public SurveyDtos.SurveyDto get(UUID id, AuthenticatedUser actor) {
        Survey survey = require(id);
        if (!accessPolicy.canView(actor, survey)) {
            throw ApiException.forbidden("Нет доступа к этому опросу");
        }
        return toDto(survey);
    }

    public List<SurveyDtos.SurveyDto> list(AuthenticatedUser actor, String search) {
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        return surveyRepository.findAllByOrderByCreatedAtDesc().stream()
                .filter(survey -> actor.role() == Role.EMPLOYEE
                        ? accessPolicy.canManage(actor, survey)
                        : accessPolicy.canView(actor, survey))
                .filter(survey -> query.isEmpty() || survey.getTitle().toLowerCase(Locale.ROOT).contains(query))
                .map(this::toDto)
                .toList();
    }

    public SurveyDtos.SurveyStatsDto stats(UUID id, AuthenticatedUser actor) {
        Survey survey = require(id);
        if (!accessPolicy.canView(actor, survey)) {
            throw ApiException.forbidden("Нет доступа к этому опросу");
        }
        return invitationQueryService.stats(id);
    }

    @Transactional
    public SurveyDtos.DeleteResponse delete(UUID id, AuthenticatedUser actor) {
        Survey survey = require(id);
        if (actor.role() != Role.HR) {
            throw ApiException.forbidden("Удалять опросы может только HR");
        }
        deletionService.delete(id, "MANUAL");
        return new SurveyDtos.DeleteResponse(id, "Опрос удалён");
    }

    public Survey require(UUID id) {
        return surveyRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Опрос не найден"));
    }

    private List<SurveyDtos.QuestionInput> resolveQuestionInputs(SurveyDtos.CreateSurveyRequest request) {
        if (request.questions() != null && !request.questions().isEmpty()) {
            return request.questions();
        }
        if (request.templateId() == null) {
            return List.of();
        }
        Template template = templateService.require(request.templateId());
        List<SurveyDtos.QuestionInput> fromTemplate = new ArrayList<>();
        template.getQuestions().stream()
                .sorted(Comparator.comparingInt(TemplateQuestion::getOrderIndex))
                .forEach(question -> fromTemplate.add(new SurveyDtos.QuestionInput(
                        question.getText(),
                        question.getType(),
                        templateService.readOptions(question.getOptionsJson()),
                        question.isRequired()
                )));
        return fromTemplate;
    }

    private void applyQuestions(Survey survey, List<SurveyDtos.QuestionInput> inputs) {
        int order = 0;
        for (SurveyDtos.QuestionInput input : inputs) {
            validateQuestion(input);
            Question question = new Question();
            question.setText(input.text().trim());
            question.setType(input.type());
            question.setRequired(input.required());
            question.setOrderIndex(order++);
            question.setOptionsJson(serializeOptions(input));
            survey.addQuestion(question);
        }
    }

    private void validateQuestion(SurveyDtos.QuestionInput input) {
        if (input.text() == null || input.text().isBlank()) {
            throw ApiException.badRequest("Текст вопроса не может быть пустым");
        }
        if (input.type() == null) {
            throw ApiException.badRequest("Укажите тип вопроса");
        }
        if ((input.type() == QuestionType.SINGLE_CHOICE || input.type() == QuestionType.MULTIPLE_CHOICE)
                && (input.options() == null || input.options().stream()
                .filter(option -> option != null && !option.isBlank()).count() < 2)) {
            throw ApiException.badRequest("Для вопроса с выбором нужно минимум два варианта ответа");
        }
    }

    private String serializeOptions(SurveyDtos.QuestionInput input) {
        List<String> options;
        if (input.type() == QuestionType.YES_NO) {
            options = List.of("Да", "Нет");
        } else if (input.type() == QuestionType.SINGLE_CHOICE || input.type() == QuestionType.MULTIPLE_CHOICE) {
            options = input.options().stream()
                    .filter(option -> option != null && !option.isBlank())
                    .map(String::trim)
                    .toList();
        } else {
            return null;
        }
        try {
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

    private void validateTitle(String title) {
        if (title == null || title.trim().length() < 3) {
            throw ApiException.badRequest("Тема опроса должна содержать минимум 3 символа");
        }
    }

    private void validateDates(Instant start, Instant end) {
        if (start == null || end == null) {
            throw ApiException.badRequest("Укажите даты начала и окончания опроса");
        }
        if (!end.isAfter(start)) {
            throw ApiException.badRequest("Дата окончания должна быть позже даты начала");
        }
    }

    private SurveyDtos.SurveyDto toDto(Survey survey) {
        List<SurveyDtos.QuestionDto> questions = survey.getQuestions().stream()
                .sorted(Comparator.comparingInt(Question::getOrderIndex))
                .map(question -> new SurveyDtos.QuestionDto(
                        question.getId(),
                        question.getText(),
                        question.getType(),
                        readOptions(question.getOptionsJson()),
                        question.isRequired(),
                        question.getOrderIndex()))
                .toList();
        long invited = invitationQueryService.invitedCount(survey.getId());
        long completed = invitationQueryService.completedCount(survey.getId());
        return new SurveyDtos.SurveyDto(
                survey.getId(),
                survey.getTitle(),
                survey.getDescription(),
                survey.getStatus(),
                survey.getAuthor() == null ? null : survey.getAuthor().getFullName(),
                survey.getTemplate() == null ? null : survey.getTemplate().getId(),
                survey.getStartDate(),
                survey.getEndDate(),
                survey.getAutoDeleteDays(),
                survey.isDeleteAfterExport(),
                survey.isAnonymous(),
                survey.is360(),
                survey.getTargetEmployee() == null ? null : survey.getTargetEmployee().getId(),
                survey.getTargetEmployee() == null ? null : survey.getTargetEmployee().getFullName(),
                survey.getCreatedAt(),
                survey.getLaunchedAt(),
                questions.size(),
                invited,
                completed,
                questions
        );
    }

    public SurveyDtos.SurveyDto toDtoPublic(Survey survey) {
        return toDto(survey);
    }
}
