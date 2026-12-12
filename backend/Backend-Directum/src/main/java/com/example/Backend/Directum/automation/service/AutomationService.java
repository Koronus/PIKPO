package com.example.Backend.Directum.automation.service;

import com.example.Backend.Directum.automation.domain.EventLog;
import com.example.Backend.Directum.automation.domain.EventRule;
import com.example.Backend.Directum.automation.domain.EventType;
import com.example.Backend.Directum.automation.domain.TargetRole;
import com.example.Backend.Directum.automation.repository.EventLogRepository;
import com.example.Backend.Directum.automation.repository.EventRuleRepository;
import com.example.Backend.Directum.automation.web.AutomationDtos;
import com.example.Backend.Directum.common.audit.AuditService;
import com.example.Backend.Directum.common.config.AppProperties;
import com.example.Backend.Directum.common.error.ApiException;
import com.example.Backend.Directum.common.security.AuthenticatedUser;
import com.example.Backend.Directum.template.domain.TemplateStatus;
import com.example.Backend.Directum.template.service.TemplateService;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.service.EmployeeDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Агент событий (FR-06, FR-07, FR-08) и журнал обработки (FR-19).
 */
@Service
public class AutomationService {

    private static final Logger log = LoggerFactory.getLogger(AutomationService.class);

    private final EventRuleRepository ruleRepository;
    private final EventLogRepository eventLogRepository;
    private final TemplateService templateService;
    private final EmployeeDirectory employeeDirectory;
    private final AutomationSurveyCreator creator;
    private final AuditService auditService;
    private final AppProperties properties;

    public AutomationService(EventRuleRepository ruleRepository,
                             EventLogRepository eventLogRepository,
                             TemplateService templateService,
                             EmployeeDirectory employeeDirectory,
                             AutomationSurveyCreator creator,
                             AuditService auditService,
                             AppProperties properties) {
        this.ruleRepository = ruleRepository;
        this.eventLogRepository = eventLogRepository;
        this.templateService = templateService;
        this.employeeDirectory = employeeDirectory;
        this.creator = creator;
        this.auditService = auditService;
        this.properties = properties;
    }

    // ---------- FR-06: управление правилами ----------

    @Transactional
    public AutomationDtos.RuleDto createRule(AutomationDtos.RuleRequest request,
                                             AuthenticatedUser actor) {
        AppUser author = employeeDirectory.require(actor.id());
        EventRule rule = new EventRule();
        rule.setAuthor(author);
        rule.setCreatedAt(Instant.now());
        applyRule(rule, request);
        ruleRepository.save(rule);
        auditService.record("RULE_CREATED", "EVENT_RULE", rule.getId().toString(),
                "event=" + rule.getEventType());
        return toDto(rule);
    }

    @Transactional
    public AutomationDtos.RuleDto updateRule(UUID id, AutomationDtos.RuleRequest request) {
        EventRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Правило не найдено"));
        applyRule(rule, request);
        ruleRepository.save(rule);
        return toDto(rule);
    }

    @Transactional
    public AutomationDtos.RuleDto disableRule(UUID id) {
        EventRule rule = ruleRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Правило не найдено"));
        rule.setActive(false);
        rule.setUpdatedAt(Instant.now());
        ruleRepository.save(rule);
        return toDto(rule);
    }

    @Transactional(readOnly = true)
    public List<AutomationDtos.RuleDto> rules() {
        return ruleRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toDto).toList();
    }

    private void applyRule(EventRule rule, AutomationDtos.RuleRequest request) {
        var template = templateService.require(request.templateId());
        if (template.getStatus() == TemplateStatus.ARCHIVED) {
            throw ApiException.badRequest("Нельзя использовать архивный шаблон");
        }
        rule.setName(request.name().trim());
        rule.setEventType(request.eventType());
        rule.setTemplate(template);
        rule.setTargetRole(request.targetRole());
        rule.setOffsetDays(request.offsetDays() == null
                ? defaultOffset(request.eventType()) : request.offsetDays());
        rule.setActive(request.active() == null || request.active());
        rule.setUpdatedAt(Instant.now());
    }

    // ---------- FR-07: входящие события ----------

    @Transactional
    public AutomationDtos.WebhookResponse handleWebhook(String token,
                                                        AutomationDtos.WebhookRequest request) {
        if (!tokenMatches(token)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_WEBHOOK_TOKEN",
                    "Неверный токен webhook");
        }
        Optional<AppUser> employee = employeeDirectory.findByExternalId(request.employeeId())
                .or(() -> employeeDirectory.findByEmail(request.employeeId()));
        if (employee.isEmpty()) {
            saveLog(request.eventType(), null, request.employeeId(), "ERROR",
                    "Сотрудник не найден");
            throw ApiException.badRequest("Сотрудник не найден: " + request.employeeId());
        }
        AppUser user = employee.get();
        List<EventRule> rules = ruleRepository.findByActiveTrueAndEventType(request.eventType());
        if (rules.isEmpty()) {
            saveLog(request.eventType(), user.getId(), request.employeeId(), "SKIPPED",
                    "Нет активных правил для события");
            return new AutomationDtos.WebhookResponse("SKIPPED", 0,
                    "Нет активных правил для события " + request.eventType());
        }
        int created = 0;
        int errors = 0;
        String keyBase = request.eventType() + ":" + user.getId() + ":"
                + LocalDate.now(ZoneOffset.UTC);
        for (EventRule rule : rules) {
            try {
                created += creator.createAndLaunch(rule.getId(), user.getId(),
                        rule.getId() + ":" + keyBase);
                saveLog(request.eventType(), user.getId(), request.employeeId(), "SUCCESS",
                        "Обработано правило «" + rule.getName() + "»");
            } catch (Exception ex) {
                errors++;
                log.warn("Webhook rule failed: ruleId={}, error={}", rule.getId(),
                        ex.getClass().getSimpleName());
                saveLog(request.eventType(), user.getId(), request.employeeId(), "ERROR",
                        "Правило «" + rule.getName() + "»: " + ex.getMessage());
            }
        }
        auditService.recordSystem("WEBHOOK_PROCESSED", "EVENT", user.getId().toString(),
                "event=" + request.eventType() + ", created=" + created + ", errors=" + errors);
        return new AutomationDtos.WebhookResponse(
                errors == 0 ? "SUCCESS" : (created > 0 ? "PARTIAL" : "ERROR"),
                created,
                errors == 0 ? "Событие обработано" : "Часть правил завершилась ошибкой"
        );
    }

    // ---------- FR-08: ежедневная проверка календарных событий ----------

    @Transactional
    public int processNewbieRules() {
        List<EventRule> rules = ruleRepository.findByActiveTrueAndEventTypeIn(List.of(
                EventType.NEWBIE_2_DAYS,
                EventType.NEWBIE_1_MONTH,
                EventType.NEWBIE_3_MONTHS,
                EventType.NEWBIE_6_MONTHS,
                EventType.NEWBIE_1_YEAR
        ));
        if (rules.isEmpty()) {
            return 0;
        }
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        int created = 0;
        for (EventRule rule : rules) {
            int offset = rule.getOffsetDays() == null ? defaultOffset(rule.getEventType()) : rule.getOffsetDays();
            for (AppUser employee : employeeDirectory.activeUsers()) {
                if (employee.getHireDate() == null) {
                    continue;
                }
                if (!employee.getHireDate().plusDays(offset).equals(today)) {
                    continue;
                }
                String key = rule.getId() + ": " + employee.getId() + ":" + today;
                try {
                    created += creator.createAndLaunch(rule.getId(), employee.getId(), key);
                    saveLog(rule.getEventType(), employee.getId(), employee.getExternalId(), "SUCCESS",
                            "Создан опрос по правилу «" + rule.getName() + "»");
                } catch (Exception ex) {
                    log.warn("Auto-survey rule failed: ruleId={}, error={}", rule.getId(),
                            ex.getClass().getSimpleName());
                    saveLog(rule.getEventType(), employee.getId(), employee.getExternalId(), "ERROR",
                            ex.getMessage());
                }
            }
        }
        return created;
    }

    public List<AutomationDtos.EventLogDto> eventLogs() {
        return eventLogRepository.findTop200ByOrderByCreatedAtDesc().stream()
                .map(log -> new AutomationDtos.EventLogDto(
                        log.getId(),
                        log.getEventType() == null ? null : log.getEventType().name(),
                        log.getEmployeeId(),
                        log.getExternalEmployeeId(),
                        log.getStatus(),
                        log.getMessage(),
                        log.getCreatedAt()))
                .toList();
    }

    private void saveLog(EventType type, UUID employeeId, String externalId,
                         String status, String message) {
        EventLog eventLog = new EventLog();
        eventLog.setEventType(type);
        eventLog.setEmployeeId(employeeId);
        eventLog.setExternalEmployeeId(externalId);
        eventLog.setStatus(status);
        eventLog.setMessage(message == null ? null : message.substring(0, Math.min(1000, message.length())));
        eventLog.setCreatedAt(Instant.now());
        eventLogRepository.save(eventLog);
    }

    private boolean tokenMatches(String provided) {
        if (provided == null) {
            return false;
        }
        return MessageDigest.isEqual(
                properties.getWebhook().getToken().getBytes(StandardCharsets.UTF_8),
                provided.getBytes(StandardCharsets.UTF_8));
    }

    private int defaultOffset(EventType eventType) {
        return switch (eventType) {
            case NEWBIE_2_DAYS -> 2;
            case NEWBIE_1_MONTH -> 30;
            case NEWBIE_3_MONTHS -> 90;
            case NEWBIE_6_MONTHS -> 180;
            case NEWBIE_1_YEAR -> 365;
            default -> 0;
        };
    }

    private AutomationDtos.RuleDto toDto(EventRule rule) {
        return new AutomationDtos.RuleDto(
                rule.getId(),
                rule.getName(),
                rule.getEventType(),
                rule.getTemplate() == null ? null : rule.getTemplate().getId(),
                rule.getTemplate() == null ? null : rule.getTemplate().getTitle(),
                rule.getTargetRole(),
                rule.getOffsetDays(),
                rule.isActive(),
                rule.getAuthor() == null ? null : rule.getAuthor().getFullName(),
                rule.getCreatedAt()
        );
    }
}
