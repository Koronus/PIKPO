# Паттерны GoF в коде Backend-Directum

Документ фиксирует места осознанного применения паттернов «Банды четырёх» в реализации
прототипа. Для каждого паттерна указано: решаемая проблема, участники, файлы, выигрыш
от применения и ограничения.

Пакет исходников: `backend/Backend-Directum/src/main/java/com/example/Backend/Directum`.

---

## 1. Strategy — доступ к результатам опросов

**Проблема.** Один и тот же эндпоинт `/results` должен по-разному ограничивать выборку:
HR видит все опросы и ответы, руководитель — только прямых и косвенных подчинённых,
сотрудник к результатам не допускается. Если записать это через `if (role == HR) ... else ...`
в сервисе, каждая новая роль или правило доступа потребует правки бизнес-логики.

**Участники.**

| Роль в паттерне | Класс |
|---|---|
| Strategy | `results/service/ResultAccessStrategy.java` |
| ConcreteStrategy | `results/service/HrResultAccessStrategy.java`, `results/service/ManagerResultAccessStrategy.java` |
| Context / resolver | `results/service/ResultAccessStrategyResolver.java`, `results/service/ResultsService.java` |

```java
public interface ResultAccessStrategy {
    boolean supports(Role role);
    Set<UUID> visibleEmployeeIds(AuthenticatedUser actor); // null = без ограничения
    boolean canAccessSurvey(AuthenticatedUser actor, Survey survey, List<Invitation> invitations);
}
```

`ResultsService` не знает о ролях: он получает стратегию из
`ResultAccessStrategyResolver`, проверяет `canAccessSurvey(...)` и фильтрует приглашения
по `visibleEmployeeIds(...)`. Для роли `EMPLOYEE` резолвер возвращает отказ (403).

**Что даёт.** Правило видимости меняется заменой одного класса; `ResultsService` и
контроллер остаются неизменными. Это прямо закрывает FR-09 и NFR-01 (проверка прав на
уровне API). Тесты: `SurveyAccessPolicyTest`, `ResultsApiIntegrationTest`.

**Ограничение.** Стратегия отвечает только за видимость результатов; управление самими
опросами вынесено в `SurveyAccessPolicy`, чтобы не смешивать два контекста доступа.

---

## 2. Factory Method — экспорт отчётов и создание опроса

### 2.1. Экспорт отчётов

**Проблема.** Отчёт нужно отдавать в DOCX или PDF. Клиент (`ResultExportService`) не должен
знать про Apache POI и OpenPDF, а добавление нового формата не должно менять сервис.

| Роль в паттерне | Класс |
|---|---|
| Product | `results/export/ReportExporter.java` |
| ConcreteProduct | `results/export/DocxReportExporter.java`, `results/export/PdfReportExporter.java` |
| Creator | `results/export/ReportExporterFactory.java` |

```java
public ReportExporter get(ResultDtos.ReportFormat format) {
    ReportExporter exporter = exporters.get(format);
    if (exporter == null) {
        throw ApiException.badRequest("Неподдерживаемый формат отчёта: " + format);
    }
    return exporter;
}
```

Фабрика собирает все реализации `ReportExporter` через конструктор
`ReportExporterFactory(List<ReportExporter>)`, поэтому новый формат достаточно добавить
как ещё один `@Component` с методом `format()`.

**Что даёт.** `ResultExportService` работает с абстракцией `ReportExporter`; формат
выбирается в одной точке. Закрывает FR-10. Тесты: `ReportExporterFactoryTest`,
`ReportExportersTest`, `ResultExportServiceTest`, `ResultExportDeleteIntegrationTest`.

### 2.2. Создание опроса по шаблону

**Проблема.** Опрос создаётся из шаблона (ручной конструктор) и автоматически по правилу
HR-события. Логика копирования вопросов, выставления статуса `READY`, связывания с целевым
сотрудником и ключом идемпотентности не должна дублироваться.

| Роль в паттерне | Класс |
|---|---|
| Product | `survey/domain/Survey.java` |
| Creator | `survey/service/SurveyFactory.java` |

```java
public Survey createFromTemplate(Template template, AppUser author, String title, ...,
                                 AppUser targetEmployee, String automationKey) {
    Survey survey = new Survey();
    survey.setStatus(SurveyStatus.READY);
    ...
    for (TemplateQuestion templateQuestion : sortedQuestions) {
        survey.addQuestion(toQuestion(templateQuestion, order++));
    }
    return survey;
}
```

Фабрику используют и `SurveyService` (ручное создание), и
`automation/service/AutomationSurveyCreator.java` (автосоздание по правилам FR-06/FR-08).

**Что даёт.** Единый инвариант «опрос всегда создаётся с копией вопросов шаблона и в
статусе READY». Тест: `SurveyFactoryTest`.

---

## 3. Template Method — фоновые задачи планировщика

**Проблема.** Четыре задачи (`напоминания`, `истечение срока`, `retention`, `автоопросы`)
должны единообразно логировать старт/финиш, замерять длительность и не ронять планировщик
исключением. Дублировать `try/catch/log` в каждой задаче — источник расхождений.

| Роль в паттерне | Класс |
|---|---|
| AbstractClass | `scheduler/AbstractScheduledJob.java` |
| ConcreteClass | `scheduler/ReminderJob.java`, `scheduler/ExpiryJob.java`, `scheduler/RetentionJob.java`, `scheduler/AutoSurveyJob.java` |

```java
public abstract class AbstractScheduledJob {
    protected final void runGuarded() {
        long started = System.currentTimeMillis();
        try {
            int processed = execute();
            log.info("Scheduled job {} finished: processed={}, durationMs={}", ...);
        } catch (Exception ex) {
            log.error("Scheduled job {} failed: {}, durationMs={}", ...);
        }
    }
    protected abstract String name();
    protected abstract int execute();
}
```

Каждая задача реализует только `name()` и `execute()`, а `@Scheduled`-метод вызывает
`runGuarded()`.

**Что даёт.** Единая политика отказоустойчивости (NFR-03): ошибка одной задачи логируется
и не останавливает остальные. Тест: `RetentionJobTest` (границы срока хранения).

**Ограничение.** Паттерн не делает задачи транзакционными автоматически: `ExpiryJob`
оборачивает работу в `TransactionTemplate`, `ReminderJob` работает через сервисы с
собственными транзакциями.

---

## 4. Decorator — повторная отправка email

**Проблема.** Отправка письма может упасть из-за временного сбоя SMTP. Нужна retry-политика,
но её нежелательно «зашивать» в SMTP-клиент или в бизнес-сервис рассылки; в dev-режиме
письма вообще не отправляются, а логируются.

| Роль в паттерне | Класс |
|---|---|
| Component | `notification/sender/EmailSender.java` |
| ConcreteComponent | `notification/sender/SmtpEmailSender.java`, `notification/sender/LoggingEmailSender.java` |
| Decorator | `notification/sender/RetryingEmailSender.java` |
| Wiring | `notification/config/EmailConfig.java` |

```java
EmailSender base = properties.getMail().isEnabled()
        ? new SmtpEmailSender(mailSender, properties.getMail().getFrom())
        : new LoggingEmailSender();
return new RetryingEmailSender(base,
        properties.getMail().getMaxAttempts(),
        properties.getMail().getRetryDelayMs());
```

`RetryingEmailSender` хранит `delegate` типа `EmailSender` и при исключении повторяет
вызов до `maxAttempts` раз. `EmailService` при окончательном сбое пишет `FAILED` в
`MailLog` и оставляет приглашение в статусе `INVITED` для повторной отправки.

**Что даёт.** Retry-политика включается/выключается конфигурацией и не влияет на
`EmailService`. После исчерпания попыток ошибка фиксируется в журнале (NFR-03, FR-04).
Тест: `RetryingEmailSenderTest`, сквозная доставка — `InvitationEmailIntegrationTest`
(встроенный SMTP GreenMail, ссылка из письма открывает форму).

---

## 5. Chain of Responsibility — проверка пригласительной ссылки

**Проблема.** Перед выдачей формы и перед сохранением ответов нужно проверить цепочку
условий: токен существует; приглашение не пройдено; опрос активен; дата начала наступила;
дедлайн не истёк. Порядок проверок важен, а сообщения об ошибках различаются.

| Роль в паттерне | Класс |
|---|---|
| Handler | `participation/service/InvitationCheck.java`, `participation/service/AbstractInvitationCheck.java` |
| ConcreteHandler | `participation/service/InvitationChecks.java` (5 проверок) |
| Client / builder | `participation/service/InvitationAccessService.java` |

```java
InvitationCheck first = new InvitationChecks.TokenResolvedCheck();
first.setNext(new InvitationChecks.NotCompletedCheck())
     .setNext(new InvitationChecks.SurveyStateCheck())
     .setNext(new InvitationChecks.StartDateCheck())
     .setNext(new InvitationChecks.DeadlineCheck());
```

**Что даёт.** Проверки изолированы и переиспользуются и в `GET`, и в `POST`
`/public/surveys/take/{token}`. Новая проверка добавляется звеном цепочки. Закрывает
FR-01 и FR-14. Тест: `InvitationChecksTest` (9 сценариев, включая просроченную ссылку и
повторное прохождение).

---

## 6. Observer — события запуска опроса и завершения прохождения

**Проблема.** Запуск опроса должен инициировать email-рассылку, а завершение последнего
приглашения — перевести опрос в `COMPLETED` и записать аудит. Вызывать эти действия
напрямую из транзакции запуска/сохранения ответов нельзя: письмо должно уходить только
после успешного коммита, а сбой почты не должен откатывать ответы.

| Роль в паттерне | Класс |
|---|---|
| Subject / publisher | Spring `ApplicationEventPublisher` в `SurveyLaunchService`, `AnswerService` |
| Event | `participation/service/SurveyLaunchedEvent.java`, `InvitationCompletedEvent.java`, `common/audit/AuditEvent.java` |
| Observer | `notification/service/SurveyLaunchEmailListener.java`, `participation/service/SurveyCompletionListener.java`, `common/audit/AuditEventListener.java` |

```java
eventPublisher.publishEvent(new SurveyLaunchedEvent(surveyId, invitationIds, sendEmails));
...
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
@Async
public void onSurveyLaunched(SurveyLaunchedEvent event) { ... }
```

**Что даёт.** Транзакция запуска завершается независимо от SMTP; письма уходят после
коммита; аудит и авто-завершение опроса подписываются на события без связывания сервисов.
Закрывает FR-04, FR-15 и NFR-03. Тесты: `SurveyApiIntegrationTest`,
`PublicSurveyApiIntegrationTest`.

---

## Сводная таблица

| № | Паттерн | Ключевые классы | Требования |
|---|---|---|---|
| 1 | Strategy | `ResultAccessStrategy`, `HrResultAccessStrategy`, `ManagerResultAccessStrategy`, `ResultAccessStrategyResolver` | FR-09, NFR-01 |
| 2 | Factory Method | `ReportExporterFactory` + `DocxReportExporter`/`PdfReportExporter`; `SurveyFactory` | FR-10, FR-06/08 |
| 3 | Template Method | `AbstractScheduledJob` + `ReminderJob`/`ExpiryJob`/`RetentionJob`/`AutoSurveyJob` | FR-04, FR-08, FR-12, FR-14, NFR-03 |
| 4 | Decorator | `EmailSender`, `RetryingEmailSender`, `EmailConfig` | FR-04, NFR-03 |
| 5 | Chain of Responsibility | `InvitationCheck`, `InvitationChecks`, `InvitationAccessService` | FR-01, FR-14 |
| 6 | Observer | `SurveyLaunchedEvent`, `InvitationCompletedEvent`, listeners | FR-04, FR-15, NFR-03 |
