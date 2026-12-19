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

## 2. Bridge — экспорт отчётов

### 2.1. Экспорт отчётов

**Мост между сценарием и форматом.** `ResultExportService` управляет получением
результатов, выдачей файла и удалением по запросу. Содержимое документа он поручает
объекту с интерфейсом `ReportExporter`. Вызов одинаков для обычного экспорта
и экспорта с удалением.

```java
byte[] content = exporterFactory.get(format).export(detail);
```

| Роль | Класс | Ответственность |
|---|---|---|
| Абстракция | `ResultExportService` | Определяет порядок действий при экспорте |
| Интерфейс реализации | `ReportExporter` | Принимает данные отчёта и возвращает байты документа |
| Реализации | `PdfReportExporter`, `DocxReportExporter` | Формируют PDF и DOCX |
| Реестр | `ReportExporterFactory` | Возвращает готовый объект по формату |

**Граница независимости.** Можно изменить правила удаления без правок в экспортёрах
или изменить оформление PDF без правок в сценарии экспорта. Это упрощённый вариант
Bridge. Сценарии разделены флагом `deleteAfterExport` внутри одного сервиса.
При добавлении формата нужно также обновить расширение и MIME-тип в сервисе,
перечисление форматов и клиентский интерфейс.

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

Проверка ссылки для GET и POST сосредоточена в `PublicSurveyService.requireAvailable`. Условия доступа проверяет `PublicSurveyServiceTest`.

## 5. Observer — события запуска опроса и завершения прохождения

**Задача.** После сохранения ответов нужно проверить, остались ли открытые приглашения.
За ответы отвечает `AnswerService`, за закрытие опроса — `SurveyCompletionListener`.
Как связать их, чтобы сервису не приходилось перечислять все действия после ответа?

**Принцип работы.** Для каждого типа события создаётся свой объект `Subject`.
Он хранит список подписчиков. При публикации события он проходит по списку и
передаёт каждому подписчику один и тот же объект. Весь механизм виден в
`common/events/Subject.java`.

```java
public final class Subject<T> {
    private final List<Consumer<T>> observers = new CopyOnWriteArrayList<>();

    public void subscribe(Consumer<T> observer) {
        observers.add(observer);
    }

    public void publish(T event) {
        for (Consumer<T> observer : observers) {
            observer.accept(event);
        }
    }
}
```

Здесь `T` обозначает тип события, а `Consumer<T>` — действие, принимающее такое событие.
Вызов `accept(event)` запускает сохранённое действие. Список можно безопасно читать
из нескольких потоков. Подписки создаются при запуске приложения и действуют до его остановки.

**Где подключаются наблюдатели.** При старте приложения `ApplicationEvents` создаёт
один объект `ObserverConfig`. В нём есть три объекта `Subject`, по одному на тип события.
Когда слушатели готовы, конструктор `ApplicationEvents.Startup` явно вызывает метод регистрации.

```java
events.observers.register(audit, completion, mail, executor);
```

В `common/config/ObserverConfig.java` метод `register` добавляет три подписки.

```java
auditEvents.subscribe(audit::onAuditEvent);
completionEvents.subscribe(completion::onInvitationCompleted);
launchEvents.subscribe(event -> AfterCommit.run(() ->
        executor.execute(() -> mail.onSurveyLaunched(event))));
```

**Пример прохождения опроса.** Конструктор `AnswerService` сохраняет ссылку
на второй объект из этого же набора.

```java
this.eventPublisher = events.observers.completionEvents;
```

Запись `completion::onInvitationCompleted` сохраняет ссылку на метод. В этот момент
проверка ещё не выполняется. Когда сотрудник отправляет ответы, `AnswerService`
публикует событие через тот же объект, полученный в конструкторе.

```java
eventPublisher.publish(new InvitationCompletedEvent(invitation.getId(), survey.getId()));
```

1. Метод `publish` перебирает подписчиков и вызывает `onInvitationCompleted(event)`.
2. Слушатель загружает опрос. Если опрос активен, слушатель проверяет число ожидающих приглашений.
3. Если их осталось ноль, слушатель устанавливает статус `COMPLETED`, сохраняет время
   завершения и вызывает `AuditService.recordSystem`.
4. Сервис аудита публикует отдельное событие `AuditEvent`. Его подписчик сохраняет запись в журнале.

**Подписки в приложении**

| Издатель | Событие | Подписанный метод | Когда выполняется |
|---|---|---|---|
| `AnswerService` | `InvitationCompletedEvent` | `SurveyCompletionListener.onInvitationCompleted` | Сразу при сохранении ответов |
| `AuditService` | `AuditEvent` | `AuditEventListener.onAuditEvent` | Сразу при публикации |
| `SurveyLaunchService` | `SurveyLaunchedEvent` | `SurveyLaunchEmailListener.onSurveyLaunched` | В фоновом потоке после успешного сохранения запуска |

**Почему письма отправляются позже.** Если сотрудник получит письмо до сохранения
опроса, при откате операции ссылка окажется недействительной. Поэтому при запуске
опроса подписчик сразу регистрирует отложенное действие через `AfterCommit`.
Только после успешного завершения транзакции действие ставит рассылку в очередь
пула потоков. При откате или вне транзакции задача не создаётся.
Если `sendEmails` выключен, почтовый слушатель пропускает отправку.

**Роль Spring.** Spring создаёт объекты, передаёт зависимости и сообщает об исходе
транзакции. Все подписки перечислены в `ObserverConfig` явными вызовами `subscribe`.
Сам класс `Subject` использует только стандартную библиотеку Java.

**Расширение и проверка.** Сейчас на каждый тип события подписано одно действие.
Чтобы подключить второе, достаточно ещё раз вызвать `subscribe` у того же объекта.
В `ObserverTest.publishesToBothSubscribers` два подписчика получают одну публикацию
без запуска приложения. Второй тест проверяет постановку рассылки в очередь при
успешном завершении транзакции, откате и отсутствии транзакции.

**Ограничения.** Если синхронный обработчик выбрасывает исключение, обход прерывается.
Ошибка записи аудита может привести к откату основной операции. Фоновая рассылка
выполняется после сохранения опроса. Очередь хранится в памяти, поэтому при остановке
процесса незавершённые задачи могут потеряться.

## Сводная таблица

| № | Паттерн | Ключевые классы | Требования |
|---|---|---|---|
| 1 | Strategy | `ResultAccessStrategy`, `HrResultAccessStrategy`, `ManagerResultAccessStrategy`, `ResultAccessStrategyResolver` | FR-09, NFR-01 |
| 2 | Bridge | `ResultExportService`, `ReportExporter`, `DocxReportExporter`, `PdfReportExporter` | FR-10, FR-11 |
| 3 | Template Method | `AbstractScheduledJob` + `ReminderJob`/`ExpiryJob`/`RetentionJob`/`AutoSurveyJob` | FR-04, FR-08, FR-12, FR-14, NFR-03 |
| 4 | Decorator | `EmailSender`, `RetryingEmailSender`, `EmailConfig` | FR-04, NFR-03 |
| 5 | Observer | `SurveyLaunchedEvent`, `InvitationCompletedEvent`, listeners | FR-04, FR-15, NFR-03 |
