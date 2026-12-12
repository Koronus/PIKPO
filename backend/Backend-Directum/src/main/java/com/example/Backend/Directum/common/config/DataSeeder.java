package com.example.Backend.Directum.common.config;

import com.example.Backend.Directum.automation.domain.EventRule;
import com.example.Backend.Directum.automation.domain.EventType;
import com.example.Backend.Directum.automation.domain.TargetRole;
import com.example.Backend.Directum.automation.repository.EventRuleRepository;
import com.example.Backend.Directum.common.domain.QuestionType;
import com.example.Backend.Directum.common.domain.Role;
import com.example.Backend.Directum.participation.domain.Answer;
import com.example.Backend.Directum.participation.domain.Invitation;
import com.example.Backend.Directum.participation.repository.AnswerRepository;
import com.example.Backend.Directum.participation.service.InvitationService;
import com.example.Backend.Directum.survey.domain.Question;
import com.example.Backend.Directum.survey.domain.Survey;
import com.example.Backend.Directum.survey.domain.SurveyStatus;
import com.example.Backend.Directum.survey.repository.SurveyRepository;
import com.example.Backend.Directum.survey.service.SurveyFactory;
import com.example.Backend.Directum.template.domain.Template;
import com.example.Backend.Directum.template.domain.TemplateQuestion;
import com.example.Backend.Directum.template.domain.TemplateStatus;
import com.example.Backend.Directum.template.repository.TemplateRepository;
import com.example.Backend.Directum.user.domain.AppUser;
import com.example.Backend.Directum.user.domain.Department;
import com.example.Backend.Directum.user.repository.AppUserRepository;
import com.example.Backend.Directum.user.repository.DepartmentRepository;
import tools.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Демонстрационные данные для прототипа: организационная структура, шаблоны,
 * активный опрос с ответами и правило автоматизации.
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements CommandLineRunner {

    private static final String DEMO_PASSWORD = "Password123!";

    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final TemplateRepository templateRepository;
    private final SurveyRepository surveyRepository;
    private final AnswerRepository answerRepository;
    private final EventRuleRepository eventRuleRepository;
    private final InvitationService invitationService;
    private final SurveyFactory surveyFactory;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    public DataSeeder(AppUserRepository userRepository,
                      DepartmentRepository departmentRepository,
                      TemplateRepository templateRepository,
                      SurveyRepository surveyRepository,
                      AnswerRepository answerRepository,
                      EventRuleRepository eventRuleRepository,
                      InvitationService invitationService,
                      SurveyFactory surveyFactory,
                      PasswordEncoder passwordEncoder,
                      ObjectMapper objectMapper) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.templateRepository = templateRepository;
        this.surveyRepository = surveyRepository;
        this.answerRepository = answerRepository;
        this.eventRuleRepository = eventRuleRepository;
        this.invitationService = invitationService;
        this.surveyFactory = surveyFactory;
        this.passwordEncoder = passwordEncoder;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            return;
        }

        Department root = department("DEPT-ROOT", "Дирекция", null);
        Department it = department("DEPT-IT", "Отдел разработки", root);
        Department hr = department("DEPT-HR", "Отдел кадров", root);

        AppUser hrUser = user("EMP-HR", "Анна Смирнова", "hr@directum.ru", Role.HR, hr,
                null, null, LocalDate.now().minusYears(3), "HR-директор");
        AppUser manager = user("EMP-MGR", "Иван Петров", "manager@directum.ru", Role.MANAGER, it,
                null, null, LocalDate.now().minusYears(2), "Руководитель разработки");
        AppUser ivanov = user("EMP-001", "Иванов Иван", "ivanov@directum.ru", Role.EMPLOYEE, it,
                manager, manager, LocalDate.now().minusDays(2), "Разработчик");
        AppUser petrova = user("EMP-002", "Петрова Мария", "petrova@directum.ru", Role.EMPLOYEE, it,
                manager, null, LocalDate.now().minusDays(10), "Разработчик");
        AppUser sidorov = user("EMP-003", "Сидоров Пётр", "sidorov@directum.ru", Role.EMPLOYEE, it,
                manager, null, LocalDate.now().minusDays(40), "Тестировщик");

        Template onboarding = template(hrUser, "Адаптация новичка",
                "Еженедельный опрос о ходе адаптации новых сотрудников.", List.of(
                        new QuestionSeed("Насколько комфортно прошла первая неделя?", QuestionType.SCALE, null, true),
                        new QuestionSeed("Нужна ли дополнительная помощь наставника?", QuestionType.YES_NO, null, true),
                        new QuestionSeed("Как часто вы общаетесь с руководителем?", QuestionType.SINGLE_CHOICE,
                                List.of("Ежедневно", "Несколько раз в неделю", "Раз в неделю", "Реже"), true),
                        new QuestionSeed("Какие ресурсы оказались полезны?", QuestionType.MULTIPLE_CHOICE,
                                List.of("Wiki", "Наставник", "Команда", "Курсы"), true),
                        new QuestionSeed("Что можно улучшить в адаптации?", QuestionType.TEXT, null, false)
                ));
        template(hrUser, "Оценка 360",
                "Оценка компетенций сотрудника его руководителем, коллегами и подчинёнными.", List.of(
                        new QuestionSeed("Оцените качество коммуникации", QuestionType.SCALE, null, true),
                        new QuestionSeed("Оцените качество планирования", QuestionType.SCALE, null, true),
                        new QuestionSeed("Оцените готовность помогать коллегам", QuestionType.SCALE, null, true),
                        new QuestionSeed("Сильная сторона сотрудника", QuestionType.TEXT, null, false)
                ));

        Instant now = Instant.now();
        Survey survey = surveyFactory.createFromTemplate(
                onboarding,
                hrUser,
                "Пульс-опрос: адаптация новых сотрудников",
                "Проверка комфорта новичков на второй день работы.",
                now.minus(1, ChronoUnit.DAYS),
                now.plus(10, ChronoUnit.DAYS),
                30,
                false,
                null,
                "seed-onboarding-pulse"
        );
        survey.setStatus(SurveyStatus.ACTIVE);
        survey.setLaunchedAt(now.minus(1, ChronoUnit.DAYS));
        surveyRepository.save(survey);

        List<Invitation> invitations = invitationService.createForSurvey(survey, List.of(
                new InvitationService.ParticipantSpec(ivanov.getId(), null),
                new InvitationService.ParticipantSpec(petrova.getId(), null),
                new InvitationService.ParticipantSpec(sidorov.getId(), null)
        ));
        if (invitations.size() >= 2) {
            seedAnswers(survey, invitations.get(0), 9, "Несколько раз в неделю",
                    List.of("Wiki", "Наставник"), "Больше парного программирования.");
            invitationService.markCompleted(invitations.get(0));
            seedAnswers(survey, invitations.get(1), 7, "Раз в неделю",
                    List.of("Команда", "Курсы"), "Уточнить доступы в первый день.");
            invitationService.markCompleted(invitations.get(1));
        }

        EventRule rule = new EventRule();
        rule.setName("Адаптация: опрос новичка через 2 дня");
        rule.setEventType(EventType.NEWBIE_2_DAYS);
        rule.setTemplate(onboarding);
        rule.setTargetRole(TargetRole.SELF);
        rule.setOffsetDays(2);
        rule.setAuthor(hrUser);
        rule.setActive(true);
        rule.setCreatedAt(now);
        rule.setUpdatedAt(now);
        eventRuleRepository.save(rule);
    }

    private Department department(String externalId, String name, Department parent) {
        Department department = new Department();
        department.setExternalId(externalId);
        department.setName(name);
        department.setParent(parent);
        return departmentRepository.save(department);
    }

    private AppUser user(String externalId, String fullName, String email, Role role,
                         Department department, AppUser manager, AppUser mentor,
                         LocalDate hireDate, String position) {
        AppUser user = new AppUser();
        user.setExternalId(externalId);
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(DEMO_PASSWORD));
        user.setRole(role);
        user.setDepartment(department);
        user.setManager(manager);
        user.setMentor(mentor);
        user.setHireDate(hireDate);
        user.setPosition(position);
        user.setActive(true);
        user.setCreatedAt(Instant.now());
        return userRepository.save(user);
    }

    private Template template(AppUser author, String title, String description, List<QuestionSeed> seeds) {
        Template template = new Template();
        template.setAuthor(author);
        template.setTitle(title);
        template.setDescription(description);
        template.setStatus(TemplateStatus.ACTIVE);
        int order = 0;
        for (QuestionSeed seed : seeds) {
            TemplateQuestion question = new TemplateQuestion();
            question.setText(seed.text());
            question.setType(seed.type());
            question.setRequired(seed.required());
            question.setOrderIndex(order++);
            question.setOptionsJson(options(seed));
            template.addQuestion(question);
        }
        return templateRepository.save(template);
    }

    private String options(QuestionSeed seed) {
        if (seed.type() == QuestionType.YES_NO) {
            return toJson(List.of("Да", "Нет"));
        }
        if (seed.type() == QuestionType.SINGLE_CHOICE || seed.type() == QuestionType.MULTIPLE_CHOICE) {
            return toJson(seed.options());
        }
        return null;
    }

    private void seedAnswers(Survey survey, Invitation invitation, int scale,
                             String choice, List<String> multi, String text) {
        List<Answer> answers = new ArrayList<>();
        for (Question question : survey.getQuestions()) {
            switch (question.getType()) {
                case SCALE -> answers.add(answer(invitation, question, String.valueOf(scale), (double) scale));
                case YES_NO -> answers.add(answer(invitation, question, "Да", null));
                case SINGLE_CHOICE -> answers.add(answer(invitation, question, choice, null));
                case MULTIPLE_CHOICE -> answers.add(answer(invitation, question, toJson(multi), null));
                case TEXT -> answers.add(answer(invitation, question, text, null));
                default -> {
                    // Тип не участвует в демо-ответах.
                }
            }
        }
        answerRepository.saveAll(answers);
    }

    private Answer answer(Invitation invitation, Question question, String value, Double numeric) {
        Answer answer = new Answer();
        answer.setInvitation(invitation);
        answer.setQuestion(question);
        answer.setValueText(value);
        answer.setNumericValue(numeric);
        answer.setCreatedAt(Instant.now());
        return answer;
    }

    private String toJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (Exception ex) {
            throw new IllegalStateException("Не удалось сериализовать варианты ответа", ex);
        }
    }

    private record QuestionSeed(String text, QuestionType type, List<String> options, boolean required) {
    }
}
