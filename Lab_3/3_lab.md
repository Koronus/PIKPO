---
output: word_document
---

# Лабораторная работа №3. Финализация прототипа и защита

**Тема:** Разработка корпоративной платформы сбора и анализа обратной связи сотрудников
(на примере ООО «Директум»).

**Состав команды:** 2 человека (командный вариант: 2 UML-диаграммы последовательности,
не менее 15 модульных и 4 интеграционных тестов).

**Репозиторий:** единый Git-репозиторий курса, содержит `Lab_1/`, `Lab_2/`, `Lab_3/`,
`backend/`, `frontend/`, `docs/`.

---

## 1. Цель работы и итоговый результат

Цель — довести прототип внутреннего сервиса опросов до рабочего состояния, реализовать
100 % Must-have требований ЛР 1, показать в коде архитектуру модульного монолита из ЛР 2,
продемонстрировать не менее трёх паттернов GoF, покрыть ключевую логику тестами,
подготовить UML-диаграммы последовательности и средства развёртывания.

Итог:

* реализованы все 14 Must-have функциональных требований (FR-01 – FR-12, FR-14) и
  четыре Must-have нефункциональных требования (NFR-01 – NFR-04);
* дополнительно закрыты FR-13, FR-15 – FR-19, FR-21 – FR-23 (360°, статусы рассылки,
  аудит, журнал событий, ручное удаление, часовой пояс, сводка по рассылке);
* в отчёте разобраны три паттерна GoF — Decorator, Observer и Bridge.
* backend: 82 автоматических теста (50 модульных + 32 интеграционных), все проходят;
* frontend: production-сборка Vite выполняется без ошибок;
* система развёрнута и проверена через Docker Compose: PostgreSQL + Mailpit (SMTP) +
  Spring Boot + nginx + React SPA, `docker compose up -d` поднимает стенд «одной командой»;
* рассылка приглашений проверена сквозным тестом с реальным SMTP (GreenMail) и вручную
  на Docker-стенде: письмо доставлено, ссылка `/take/{token}` открывает форму.

---

## 2. Реализация архитектуры ЛР 2 в коде

### 2.1. Структура репозитория

```text
.
├── backend/Backend-Directum/       # Spring Boot 4, Java 21, Maven
│   ├── src/main/java/com/example/Backend/Directum/
│   │   ├── auth/                   # вход, JWT, /auth/me
│   │   ├── user/                   # сотрудники, подразделения, Excel-импорт
│   │   ├── survey/                 # опросы, вопросы, жизненный цикл
│   │   ├── template/               # шаблоны опросов
│   │   ├── participation/          # приглашения, ответы, публичное прохождение
│   │   ├── results/                # аналитика, доступ, экспорт DOCX/PDF
│   │   ├── notification/           # email, журнал рассылки
│   │   ├── automation/             # правила, webhook, журнал событий
│   │   ├── scheduler/              # напоминания, expiry, retention, автоопросы
│   │   ├── settings/               # настройки и ручной запуск job-ов
│   │   └── common/                 # security, audit, error, config
│   ├── src/test/java/...           # 50 unit + 32 integration
│   └── Dockerfile
├── frontend/                       # React 19 + TypeScript + MUI + Vite
│   ├── src/pages/                  # 9 экранов
│   ├── nginx.conf                  # SPA + reverse proxy /api
│   └── Dockerfile
├── docker-compose.yml              # db + mailpit + backend + frontend
├── docs/PATTERNS.md                # подробный разбор паттернов GoF
├── Lab_1/1_lab.md
├── Lab_2/2_lab.md
└── Lab_3/3_lab.md                  # этот отчёт
```

### 2.2. Модульный монолит

Backend — модульный монолит: единый процесс и единая БД, но код разделён по предметным
областям. Каждый модуль содержит свои `domain`, `repository`, `service`, `web`; доступ к
данным другого модуля идёт через сервис или порт, а не через его репозитории.

| Модуль | Пакет | Ответственность | Ключевые классы |
|---|---|---|---|
| Аутентификация | `auth`, `common.security` | JWT, вход, RBAC | `AuthService`, `JwtService`, `JwtAuthenticationFilter`, `SecurityConfig` |
| Сотрудники | `user` | дерево подчинённости, импорт Excel | `EmployeeService`, `EmployeeHierarchyService`, `PoiEmployeeImportParser` |
| Опросы | `survey` | CRUD, запуск, удаление, политика доступа | `SurveyService`, `SurveyFactory`, `SurveyLaunchService`*, `SurveyDeletionService` |
| Шаблоны | `template` | библиотека шаблонов и вопросов | `TemplateService`, `Template`, `TemplateQuestion` |
| Прохождение | `participation` | приглашения, ответы, публичные ссылки | `InvitationService`, `AnswerService`, `PublicSurveyService` |
| Результаты | `results` | агрегация, RBAC-фильтрация, экспорт | `ResultsService`, `ResultAccessStrategy`, `ReportExporterFactory` |
| Уведомления | `notification` | email, retry, журнал писем | `EmailService`, `RetryingEmailSender`, `SmtpEmailSender` |
| Автоматизация | `automation` | правила, webhook, журнал событий | `AutomationService`, `AutomationSurveyCreator` |
| Планировщик | `scheduler` | cron-задачи | `AbstractScheduledJob`, `ReminderJob`, `ExpiryJob`, `RetentionJob`, `AutoSurveyJob` |
| Настройки | `settings` | параметры, запуск job-ов | `SettingsController` |

\* `SurveyLaunchService` физически находится в `participation`, так как управляет
приглашениями; это осознанное решение, зафиксированное ниже в разделе отклонений.

Поток вызова выдержан по схеме ЛР 2:

```text
HTTP → Controller (@RestController)
     → Service (бизнес-правила, @Transactional)
     → Repository (Spring Data JPA)
     → Domain (JPA-сущности)
```

Контроллеры не содержат бизнес-логики: они валидируют DTO, получают
`AuthenticatedUser` и делегируют сервису. Транзакции открываются на уровне сервисов.
Ошибки приводятся к единому `ErrorResponse` через `GlobalExceptionHandler`.

### 2.3. Границы модулей

Чтобы модульный монолит не превратился в «большой комок», используются порты и фасады:

* `survey.service.ParticipationCleanupPort` — порт удаления приглашений и ответов;
  реализация `participation.service.ParticipationCleanupService`. Модуль опросов не
  зависит от репозиториев модуля прохождения.
* `user.service.EmployeeDirectory` — фасад справочника сотрудников для остальных модулей.
* `participation.service.InvitationQueryService` / `AnswerQueryService` — read-модели,
  через которые `results` получает данные, не обращаясь к чужим репозиториям напрямую.
* `notification` подписывается на события `participation` через явную подписку в `ObserverConfig`.

### 2.4. Соответствие структурной схеме ЛР 2

| Компонент ЛР 2 | Реализация в коде | Статус |
|---|---|---|
| Браузер, React SPA | `frontend/src`, React 19 + Router + MUI | Соответствует |
| Nginx: статика + `/api` | `frontend/nginx.conf`, `frontend/Dockerfile` | Соответствует |
| REST API | 15 контроллеров, JSON DTO | Соответствует |
| Spring Security, RBAC, JWT | `SecurityConfig`, `@PreAuthorize`, `JwtAuthenticationFilter` | Соответствует |
| Домен опросов и шаблонов | пакеты `survey`, `template` | Соответствует |
| Движок прохождения | пакет `participation`, `PublicSurveyService` | Соответствует |
| Аналитика и экспорт | пакет `results`, Apache POI + OpenPDF | Соответствует |
| Агент событий (webhook) | `WebhookController`, `AutomationService` | Соответствует |
| Импорт иерархии Excel | `EmployeeController`, `PoiEmployeeImportParser` | Соответствует |
| Email-рассылка | `EmailService`, SMTP/Logging sender + retry | Соответствует |
| Планировщик | 4 задачи на `@Scheduled` | Соответствует |
| PostgreSQL | `docker-compose.yml`, профиль окружения | Соответствует |
| Flyway | не включён, схема через `ddl-auto=update` | Отклонение, см. 2.5 |
| JWT access + refresh | только access-JWT | Отклонение, см. 2.5 |

### 2.5. Отклонения от ЛР 2 и их обоснование

| Решение ЛР 2 | Фактически | Причина и последствия |
|---|---|---|
| Spring Boot 3 | Spring Boot 4.0.6, Java 21 | Версия поднята при настройке окружения; functional-код и API не изменились. Boot 4 использует Jackson 3 (`tools.jackson.*`) и отдельный starter `spring-boot-starter-webmvc-test` — это отражено в `pom.xml`. |
| React 18 | React 19, MUI 9, Vite 8, Router 7 | Актуальные версии на момент финализации; сборка и все сценарии проверены. |
| Flyway | `ddl-auto=update`; H2 для dev/тестов, PostgreSQL в Docker | Для прототипа важнее скорость итераций; схема ещё меняется. В production-контуре PostgreSQL, данные сохраняются в named volume. Переход на Flyway — первый шаг следующей итерации; схема уже стабильна. |
| access + refresh JWT, refresh в HttpOnly cookie | один access-JWT (8 ч) в `localStorage` | Упрощение для учебного прототипа. RBAC и проверка токена на каждом запросе сохранены. Риск XSS осознан; в следующей итерации — refresh-cookie и короткий access. |
| `POST /results/{id}/request-access` | не реализован | Относится к Should-have US-12 (выдача доступа по запросу). Must-have FR-09 закрыт автоматической фильтрацией по иерархии. |
| `GET/PUT /settings/integrations` | `GET/PATCH /settings`, SMTP и webhook-токен в env | Секреты не хранятся в БД и не отдаются в UI — это усиливает NFR-01. |
| `SurveyLaunchService` в домене опросов | в пакете `participation` | Запуск создаёт приглашения; размещение в модуле прохождения исключает циклическую зависимость `survey ↔ participation`. |

---

## 3. Покрытие Must-have требований ЛР 1

### 3.1. Функциональные требования

| ID | Как реализовано | Где в коде | Проверка |
|---|---|---|---|
| **FR-01** | Публичная ссылка `/take/{token}`: токен ищется в БД, проверяются статус приглашения, статус и даты опроса; повторное прохождение и просрочка блокируются с `403`; после отправки — экран подтверждения | `PublicSurveyController`, `PublicSurveyService`, `TakeSurveyPage.tsx` | `PublicSurveyApiIntegrationTest` (4), `PublicSurveyServiceTest` (9) |
| **FR-02** | Создание опроса: тема ≥ 3 символов, обе даты обязательны, `endDate > startDate`; статус `DRAFT`/`READY`; после сохранения — переход к списку | `SurveyService.create`, `SurveyDtos.CreateSurveyRequest`, `CreateSurveyPage.tsx` | `SurveyApiIntegrationTest` (5) |
| **FR-03** | Шаблоны как отдельная сущность; конструктор поддерживает 5 типов вопросов (`SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `TEXT`, `SCALE`, `YES_NO`); применение шаблона копирует вопросы, не меняя исходный шаблон | `TemplateService`, `TemplateController`, `SurveyFactory`, `TemplatesPage.tsx`, `CreateSurveyPage.tsx` | `TemplateApiIntegrationTest` (3), `SurveyFactoryTest` (3) |
| **FR-04** | Письмо с темой опроса, дедлайном и уникальной ссылкой; реальная отправка через SMTP (`SmtpEmailSender`), логирующий sender в dev; напоминания по cron; журнал `MailLog` со статусом и типом; ссылка из письма проверена сквозным тестом и вручную на Docker-стенде | `EmailService`, `SurveyLaunchEmailListener`, `SmtpEmailSender`, `LoggingEmailSender`, `RetryingEmailSender`, `ReminderJob`, `MailLogController` | `InvitationEmailIntegrationTest` (реальный SMTP через GreenMail), `RetryingEmailSenderTest` (4) |
| **FR-05** | Импорт `.xlsx/.xls`: проверка колонок, upsert по externalId/email, построение дерева подразделений независимо от порядка строк, обнаружение циклов, отчёт с номерами строк; поддержаны русские заголовки шаблона | `PoiEmployeeImportParser`, `EmployeeImportService`, `EmployeeController`, `EmployeesPage.tsx` | `EmployeeImportApiIntegrationTest` (3) |
| **FR-06** | HR создаёт/редактирует/отключает правило: тип события, шаблон, целевая роль (`SELF`/`MANAGER`/`MENTOR`/`PEER`), смещение в днях, признак активности | `EventRule`, `RuleController`, `AutomationService`, `SettingsPage.tsx` | `AutomationApiIntegrationTest` (3) |
| **FR-07** | `POST /webhooks/hr-system` с токеном `X-Webhook-Token`: поиск сотрудника по externalId/email, применение активных правил, идемпотентный ключ, журнал `EventLog`, `400` при неизвестном сотруднике, `401` при неверном токене | `WebhookController`, `AutomationService.handleWebhook`, `AutomationSurveyCreator` | `AutomationApiIntegrationTest` (3) |
| **FR-08** | Ежедневный `AutoSurveyJob` проверяет даты найма и создаёт опросы по правилам новичка (2 дня, 1/3/6/12 месяцев), запускает рассылку; ключ идемпотентности исключает дубли | `AutoSurveyJob`, `AutomationService.processNewbieRules` | Ручной сценарий + `AutomationApiIntegrationTest` (общий сервис создания) |
| **FR-09** | HR видит все опросы; руководитель — только прямых и косвенных подчинённых; сотрудник к результатам не допускается; чужой опрос → `403`; фильтрация по названию/статусу | `ResultsService`, `ResultAccessStrategy`, `ManagerResultAccessStrategy`, `HrResultAccessStrategy`, `ResultsPage.tsx` | `ResultsApiIntegrationTest` (5), `SurveyAccessPolicyTest` (9) |
| **FR-10** | Экспорт в DOCX/PDF: группировка по вопросам и респондентам, для 360° — по категориям оценивающих, анонимность сохраняется; проверка прав перед генерацией; файл формируется в памяти и отдаётся потоком | `ReportExporter`, `DocxReportExporter`, `PdfReportExporter`, `ReportExporterFactory`, `ResultExportService` | `ReportExporterFactoryTest` (2), `ReportExportersTest` (3), `ResultExportServiceTest` (3) |
| **FR-11** | «Экспортировать и удалить»: файл генерируется первым, затем удаляются ответы → приглашения → опрос и вопросы; при ошибке генерации данные остаются; факт удаления пишется в аудит; ссылки перестают работать | `ResultExportService`, `SurveyDeletionService`, `ParticipationCleanupService`, `ParticipationCleanupPort` | `ResultExportDeleteIntegrationTest` (1, реальная H2-БД) |
| **FR-12** | Срок хранения задаётся на уровне опроса или глобально (`app.retention.default-days`); `0` — хранить бессрочно; `RetentionJob` ежедневно удаляет завершённые/просроченные опросы и связанные данные, пишет аудит | `RetentionJob`, `SurveyDeletionService`, `application.yml` | `RetentionJobTest` (4) |
| **FR-14** | Просроченный опрос нельзя открыть и сохранить ответы; `ExpiryJob` переводит опрос в `EXPIRED`, а ожидающие приглашения — в `EXPIRED`; напоминания не уходят после дедлайна | `ExpiryJob`, `ReminderJob`, `PublicSurveyService` | `PublicSurveyServiceTest` (9), `PublicSurveyApiIntegrationTest` (4) |

### 3.2. Нефункциональные требования

| ID | Как обеспечено | Подтверждение |
|---|---|---|
| **NFR-01** | Пароли — BCrypt; JWT подписывается секретом из `APP_JWT_SECRET`; секреты БД/SMTP — env, `.env.example`; RBAC на URL и методах (`@PreAuthorize`); проверка иерархии в `ManagerResultAccessStrategy`; тексты ответов не логируются; удаление после экспорта и по retention | `SecurityConfig`, `JwtService`, `ResultAccessStrategy`, compose env, `ResultExportDeleteIntegrationTest` |
| **NFR-02** | Экспорт в памяти без временных файлов; Apache POI/OpenPDF; SPA собирается минифицированной; ответы API на демо-объёме быстрые. Нагрузочный smoke: 50 параллельных `GET /api/surveys` через nginx — p95 = **135 мс**, max = 140 мс, все `200` (локальный стенд). Полноценный k6-тест — в следующей итерации | замер от 13.12.2026, production build Vite |
| **NFR-03** | `AbstractScheduledJob` изолирует исключения и логирует длительность; идемпотентные ключи (`automation_key`, ключ webhook = правило + сотрудник + дата); `/health` с проверкой БД; retry email + `MailLog.FAILED`; `docker healthcheck` | `AbstractScheduledJob`, `AutomationSurveyCreator`, `HealthController`, `RetryingEmailSender` |
| **NFR-04** | Dockerfile для backend и frontend, `docker-compose.yml`, nginx проксирует `/api` и раздаёт SPA, named volume для PostgreSQL, healthcheck и `depends_on: condition: service_healthy`; запуск `docker compose up -d` | Проверено: образы собраны, стенд поднялся, `/health` = `UP`, `database` = `UP`, SPA отдаёт `200`, вход через `/api/auth/login` — `200` |

### 3.3. Дополнительно реализованные требования

| ID | Что сделано |
|---|---|
| **FR-13** | Опрос 360°: `is360`, `targetEmployee`, категории `SELF`/`MANAGER`/`PEER`/`SUBORDINATE`, индивидуальные приглашения, агрегация по категориям, маскировка автора текстовых ответов |
| **FR-15** | Статусы `INVITED → SENT → REMINDED → COMPLETED/EXPIRED`, журнал писем, статистика по опросу, история сотрудника `/surveys/my-history` |
| **FR-16** | Рекурсивное дерево `manager_id`, обход подчинённых, использование иерархии при фильтрации результатов и автосоздании |
| **FR-17** | RBAC на всех эндпоинтах; выдача/отзыв индивидуального доступа к результатам не реализованы (Should) |
| **FR-18** | Ручное удаление опроса HR с подтверждением в UI и записью в аудит |
| **FR-19** | Журнал webhook-событий с успехом/ошибкой/пропуском, не останавливает обработку остальных правил |
| **FR-21** | Все даты хранятся как `Instant` (UTC), отображение — в локальной зоне браузера |
| **FR-22** | Аудит действий: запуск, удаление, экспорт, изменение правил, webhook, завершение опроса |
| **FR-23** | Счётчики «приглашено/отправлено/напомнено/пройдено» и процент завершения в карточке опроса |

---

## 4. Паттерны GoF в коде

В разделе разобраны три паттерна GoF. Декоратор управляет повторными попытками отправки писем, наблюдатель связывает события с обработчиками, мост отделяет сценарий экспорта от формирования документа.

### 4.1. Decorator — retry при отправке email

**Проблема:** отправка письма через SMTP может временно не сработать — сервер недоступен,
сеть нестабильна, сработал таймаут. Нужно повторить попытку несколько раз с задержкой и
залогировать каждую неудачу. При этом:

- retry не должен быть вшит в `SmtpEmailSender` — иначе он смешивается с адаптацией к SMTP;
- retry не должен находиться в `EmailService` — иначе бизнес-логика рассылки знает о
  транспорте и повторных попытках;
- в dev-режиме вместо SMTP используется `LoggingEmailSender`, и retry должен уметь
  оборачивать **любой** отправитель, а не только SMTP.

**Решение:** паттерн Decorator (обёртка). Есть общий компонент `EmailSender`, конкретные
отправители `SmtpEmailSender` и `LoggingEmailSender`, а `RetryingEmailSender` реализует тот
же интерфейс, хранит внутри другой `EmailSender` и добавляет к его вызову политику retry.

**Общий компонент и конкретные отправители:**

```java
public interface EmailSender {
    void send(EmailMessage message) throws Exception;
}
```

`EmailSender` — порт отправки письма. `SmtpEmailSender` реализует его через
`JavaMailSender` и реально отправляет письмо. `LoggingEmailSender` используется, когда
`APP_MAIL_ENABLED=false`: письма никуда не уходят, но факт отправки пишется в лог, причём
адрес маскируется, а тело письма не логируется.

**Декоратор с retry:**

```java
public class RetryingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(RetryingEmailSender.class);

    private final EmailSender delegate;
    private final int maxAttempts;
    private final long delayMs;

    public RetryingEmailSender(EmailSender delegate, int maxAttempts, long delayMs) {
        this.delegate = delegate;
        this.maxAttempts = Math.max(1, maxAttempts);
        this.delayMs = Math.max(0, delayMs);
    }

    @Override
    public void send(EmailMessage message) throws Exception {
        Exception last = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                delegate.send(message);
                return;
            } catch (Exception ex) {
                last = ex;
                log.warn("Email send attempt {}/{} failed: {}",
                        attempt, maxAttempts, ex.getClass().getSimpleName());
                if (attempt < maxAttempts && delayMs > 0) {
                    try {
                        Thread.sleep(delayMs);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw interrupted;
                    }
                }
            }
        }
        throw last == null ? new IllegalStateException("Email send failed") : last;
    }
}
```

Что здесь важно:

- `RetryingEmailSender` реализует **тот же** интерфейс `EmailSender`, что и оборачиваемый
  объект. Для клиента это просто `EmailSender`, он не знает, что внутри обёртка.
- Поле `delegate` хранит любой `EmailSender` — `SmtpEmailSender`, `LoggingEmailSender` или
  другой декоратор. Декоратор не зависит от конкретного класса.
- В конструкторе параметры нормализуются: `maxAttempts` не меньше 1, `delayMs` не меньше 0.
- `send(...)` пытается вызвать `delegate.send(message)` не более `maxAttempts` раз. При
  успехе управление сразу возвращается.
- При ошибке сохраняется последнее исключение, пишется предупреждение с номером попытки и
  **классом** ошибки — без текста письма и без тела исключения
- Перед следующей попыткой выполняется `Thread.sleep(delayMs)`. Если поток прервали,
  флаг прерывания восстанавливается, и исключение пробрасывается дальше.
- Если все попытки исчерпаны, наружу выбрасывается последнее исключение. Это важно:
  `EmailService` должен узнать, что письмо не отправлено, и зафиксировать `FAILED`.

**Сборка декоратора — обычный класс, вызываемый явно:**

```java
public final class EmailConfig {

    private EmailConfig() {
    }

    public static EmailSender create(JavaMailSender mailSender, AppProperties properties) {
        EmailSender base = properties.getMail().isEnabled()
                ? new SmtpEmailSender(mailSender, properties.getMail().getFrom())
                : new LoggingEmailSender();
        return new RetryingEmailSender(base,
                properties.getMail().getMaxAttempts(),
                properties.getMail().getRetryDelayMs());
    }
}
```

Вызов — в конструкторе `EmailService`:

```java
public EmailService(JavaMailSender mailSender,
                    InvitationQueryService invitationQueryService,
                    InvitationService invitationService,
                    MailLogRepository mailLogRepository,
                    AppProperties properties) {
    this.emailSender = EmailConfig.create(mailSender, properties);
    ...
}
```

Здесь видна композиция: сначала выбирается базовый отправитель (SMTP или логирование), а
затем он **оборачивается** в `RetryingEmailSender`. `EmailConfig` — не Spring-бин, а обычный
класс с фабричным методом; он вызывается явно в одном месте. Поле `emailSender` в
`EmailService` при этом остаётся типом-интерфейсом `EmailSender`, поэтому сервис не знает ни
о декораторе, ни о том, какой транспорт выбран.

**Использование в `EmailService`:**

```java
try {
    emailSender.send(new EmailMessage(invitation.getEmployee().getEmail(), subject, body));
    mailLog.setStatus(MailStatus.SENT);
    mailLogRepository.save(mailLog);
    if (markSent) {
        invitationService.markSent(invitation);
    } else {
        invitationService.markReminded(invitation);
    }
    return true;
} catch (Exception ex) {
    log.warn("Email delivery failed: invitationId={}, type={}, error={}",
            invitation.getId(), type, ex.getClass().getSimpleName());
    mailLog.setStatus(MailStatus.FAILED);
    mailLog.setError(ex.getClass().getSimpleName());
    mailLogRepository.save(mailLog);
    return false;
}
```

`EmailService` вызывает `emailSender.send(...)` ровно один раз. Если декоратор смог
отправить письмо со второй или третьей попытки, для `EmailService` это обычный успех: в
`MailLog` пишется `SENT`, приглашение переводится в `SENT` или `REMINDED`. Если все попытки
провалились, декоратор пробрасывает исключение, и `EmailService` фиксирует `FAILED` с именем
класса ошибки; приглашение при этом не считается отправленным и может быть обработано
повторно.

**Почему Decorator, а не изменение классов или наследование.**

- Retry применяется к **любой** реализации `EmailSender`, включая dev-логирование. Не нужно
  создавать `RetryingSmtpEmailSender`, `RetryingLoggingEmailSender` и комбинации для других
  отправителей.
- `SmtpEmailSender` и `LoggingEmailSender` не меняются: каждый отвечает только за свой способ
  доставки. `RetryingEmailSender` отвечает только за количество попыток и задержку.
- `EmailService` не знает о retry: его код одинаков для SMTP и логирования. Политика
  повторных попыток не протекает в бизнес-логику рассылки.
- Декораторы можно наслаивать: при необходимости `RetryingEmailSender` можно обернуть,
  например, в декоратор метрик или дополнительного логирования, не меняя существующие
  классы.
- Чтобы подключить новый транспорт, нужно реализовать `EmailSender` и обновить выбор в `EmailConfig.create`. Логика повторов останется общей.

**Проверка.** В `RetryingEmailSenderTest` декоратор оборачивает лямбда-реализацию
`EmailSender` и проверяет четыре сценария: успех с первой попытки, успех с третьей попытки
при `maxAttempts=5`, проброс последнего исключения после исчерпания попыток и нормализацию
`maxAttempts=0` до одной попытки. В `InvitationEmailIntegrationTest` проверяется уже
сквозной сценарий с реальным SMTP: письмо доставляется, ссылка открывается, ответы
сохраняются.

**Ограничения.** Во время задержки `Thread.sleep` занимает поток. Декоратор повторяет попытку при любом `Exception`, включая постоянные ошибки конфигурации. Если SMTP-сервер принял письмо, но подтверждение потерялось, повтор может привести к дубликату.

### 4.2. Observer — события запуска опроса и завершения прохождения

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

### 4.3. Bridge — экспорт отчётов в PDF и DOCX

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

---

## 5. UML-диаграммы последовательности

Нажмите на изображение, чтобы открыть его в полном размере. В браузере используйте
**Ctrl + колёсико мыши** для изменения масштаба. Для увеличения без потери чёткости
откройте векторную версию по ссылке под изображением.

Номер каждого пункта совпадает с номером стрелки. В блоке `alt` выполняется одна
из альтернативных ветвей, в `opt` — действия при указанном условии, в `loop` — повторяющиеся действия.

### 5.1. Прохождение опроса сотрудником 

[![Прохождение опроса сотрудником](./diagrams/seq-participation.png)](./diagrams/seq-participation.png)

[Открыть векторную версию (SVG)](./diagrams/seq-participation.svg)

**Открытие формы и проверка токена**

1. Сотрудник открывает персональную ссылку `/take/{token}` из письма.
2. Страница `TakeSurveyPage` запрашивает форму через `GET /api/public/surveys/take/{token}`.
3. Контроллер `PublicSurveyController` передаёт токен в `PublicSurveyService.get(token)`.
4. Сервис вызывает собственный метод `requireAvailable(token)`.
5. Метод запрашивает приглашение через `InvitationRepository.findByToken(token)`.
6. Репозиторий возвращает найденное приглашение в `Optional` или пустой `Optional`, если токен неизвестен.
7. Сервис проверяет наличие приглашения, его статус, наличие и активность опроса, дату начала и срок окончания. Первая нарушенная проверка определяет причину отказа.

**Если ссылка недоступна, выполняются шаги 8–9. При успешной проверке сценарий продолжается с шага 10.**

8. `PublicSurveyService` выбрасывает `ApiException.forbidden` с причиной отказа.
9. `GlobalExceptionHandler` формирует ответ HTTP 403. Браузер получает сообщение об ошибке без вопросов опроса.

**Получение вопросов и отправка ответов**

10. Сервис возвращает контроллеру `PublicSurveyDto` с данными опроса и упорядоченным списком вопросов.
11. Контроллер отвечает HTTP 200. Страница отображает форму.
12. Сотрудник заполняет форму и нажимает «Отправить».
13. Страница отправляет ответы через `POST /api/public/surveys/take/{token}`.
14. Контроллер вызывает `PublicSurveyService.submit(token, request)`.
15. Сервис повторно вызывает `requireAvailable(token)`, поскольку доступ мог измениться за время заполнения формы.
16. Сервис заново запрашивает приглашение по токену в репозитории.
17. Репозиторий возвращает актуальное приглашение либо пустой результат.
18. Сервис повторно проверяет статусы и даты. Если время окончания уже наступило, отправка запрещена.

**Если доступ утрачен, выполняются шаги 19–20. При сохранении доступа сценарий продолжается с шага 21.**

19. Сервис выбрасывает `ApiException.forbidden` до передачи ответов на сохранение.
20. Обработчик ошибок возвращает HTTP 403. Ответы сотрудника не сохраняются.

**Сохранение корректных ответов**

21. `PublicSurveyService` передаёт проверенное приглашение и ответы в `AnswerService.submit(invitation, request)`.
22. `AnswerService` проверяет принадлежность вопросов опросу, отсутствие повторов, обязательные поля и допустимость значений. Из корректных данных он формирует объекты ответов.
23. Сервис передаёт подготовленные ответы в `AnswerRepository.saveAll(answers)`.
24. Сервис вызывает `InvitationService.markCompleted(invitation)`, чтобы отметить прохождение по этой ссылке.
25. `InvitationService` сохраняет приглашение со статусом `COMPLETED`. У остальных участников ещё могут оставаться открытые приглашения.

**Уведомление наблюдателя и завершение опроса**

26. `AnswerService` публикует через `Subject` событие `InvitationCompletedEvent` с идентификаторами приглашения и опроса.
27. `Subject` передаёт событие подписчикам. В этом сценарии зарегистрирован метод `SurveyCompletionListener.onInvitationCompleted(event)`.
28. Слушатель запрашивает опрос по идентификатору из события. Если опрос отсутствует или уже не активен, обработка переходит к шагу 33.
29. Для активного опроса слушатель вызывает `InvitationQueryService.pendingCount(surveyId)`.
30. Сервис возвращает количество ожидающих приглашений. Если оно больше нуля, шаги 31–32 пропускаются.
31. При нулевом остатке слушатель устанавливает статус опроса `COMPLETED`, фиксирует время завершения и сохраняет опрос.
32. Слушатель вызывает `AuditService.recordSystem`, чтобы зарегистрировать действие `SURVEY_COMPLETED`.
33. Слушатель завершает обработку и возвращает управление объекту `Subject`.
34. После вызова всех подписчиков метод `publish` возвращает управление в `AnswerService`.

**Подтверждение сотруднику**

35. `AnswerService` возвращает в `PublicSurveyService` объект `SubmitResponse` с сообщением и названием опроса.
36. `PublicSurveyService` передаёт результат контроллеру.
37. Контроллер возвращает браузеру HTTP 200 с сообщением «Ответы сохранены».
38. Страница показывает сотруднику подтверждение прохождения опроса.

### 5.2. Экспорт файла с удалением данных 

[![Экспорт файла с удалением данных](./diagrams/seq-export-delete.png)](./diagrams/seq-export-delete.png)

[Открыть векторную версию (SVG)](./diagrams/seq-export-delete.svg)

**Подтверждение операции и загрузка данных**

1. HR или руководитель нажимает «Экспорт и удаление» на странице `ResultsPage`.
2. Браузер предупреждает пользователя о необратимости удаления и запрашивает подтверждение.
3. Пользователь подтверждает действие. При отмене сценарий заканчивается до отправки запроса.
4. Страница вызывает `POST /api/results/{surveyId}/export?format=DOCX&delete=true`. Для этой кнопки в интерфейсе задан формат DOCX.
5. `ResultController` передаёт идентификатор опроса, формат, признак удаления и текущего пользователя в `ResultExportService.export`.
6. Сервис экспорта вызывает `SurveyService.require(surveyId)`, чтобы получить опрос и его настройки.
7. `SurveyService` возвращает объект `Survey` с настройкой удаления после экспорта.
8. Сервис экспорта запрашивает данные отчёта через `ResultsService.detail(surveyId, actor)`.

**Проверка прав доступа**

9. `ResultsService` вызывает `ResultAccessStrategyResolver.resolve(actor)`, чтобы выбрать правила доступа по роли пользователя.
10. Резолвер возвращает реализацию `ResultAccessStrategy` для HR или руководителя.
11. `ResultsService` запрашивает опрос через `SurveyService.require`, затем загружает его приглашения для проверки прав.
12. Метод `canAccessSurvey(actor, survey, invitations)` определяет, разрешён ли доступ к результатам.

**При отказе выполняются шаги 13–17. При наличии прав сценарий продолжается с шага 18.**

13. Проверка возвращает `false`. Например, руководителю недоступны результаты чужого подразделения.
14. `ResultsService` выбрасывает `ApiException.forbidden`.
15. Исключение передаётся из сервиса экспорта на уровень контроллера. Формирование файла и удаление не запускаются.
16. `GlobalExceptionHandler` возвращает браузеру HTTP 403.
17. Страница показывает пользователю сообщение об отказе в доступе.

**Подготовка результатов и формирование файла**

18. Проверка возвращает `true`, разрешая доступ к опросу.
19. `ResultsService` запрашивает `visibleEmployeeIds(actor)`, чтобы ограничить выборку доступными сотрудниками.
20. Сервис возвращает `SurveyResultDetail` с результатами, которые пользователь вправе видеть.
21. `ResultExportService` вызывает `ReportExporterFactory.get(DOCX)` для получения реализации интерфейса `ReportExporter`.
22. Реестр возвращает объект `DocxReportExporter`.
23. Сервис вызывает `export(detail)` через интерфейс `ReportExporter`. Здесь проявляется «Мост» — сервис управляет сценарием выгрузки, а экспортёр отвечает за содержимое документа.
24. Экспортёр возвращает готовый документ в виде массива байтов. Если генерация завершится ошибкой, удаление не начнётся.

**Условное удаление данных**

Шаги 25–31 выполняются, только если пользователь запросил удаление и у опроса включена настройка `isDeleteAfterExport()`. В остальных случаях выполнение переходит к шагу 32.

25. Сервис экспорта вызывает `SurveyDeletionService.delete(surveyId, "EXPORTED")`.
26. Сервис удаления поручает `ParticipationCleanupService.deleteAllForSurvey(surveyId)` очистить связанные данные.
27. Сначала удаляются ответы. Вызов `flush()` отправляет изменения в базу данных в рамках текущей транзакции.
28. Затем удаляются приглашения и снова вызывается `flush()`.
29. `SurveyDeletionService` удаляет сам опрос и вызывает `flush()`.
30. Сервис регистрирует действие `SURVEY_DELETED` через `AuditService`.
31. Сервис удаления возвращает название удалённого опроса в `ResultExportService`.

**Передача файла пользователю**

32. Сервис экспорта возвращает контроллеру объект `ExportFile` с содержимым, именем и MIME-типом документа.
33. Контроллер отправляет HTTP 200 с файлом и заголовком `Content-Disposition`, который задаёт имя файла для скачивания.
34. Браузер начинает скачивание DOCX, а страница показывает уведомление.

**Особенность интерфейса.** После успешной выгрузки страница сообщает об удалении даже при выключенной настройке. В этом случае опрос остаётся в базе данных.

---

## 6. Тестирование

### 6.1. Общая статистика

| Тип | Классов | Тестов | Результат |
|---|---|---|---|
| Модульные (JUnit 5 + Mockito/AssertJ) | 11 | **50** | 0 failures, 0 errors |
| Интеграционные (`@SpringBootTest` + MockMvc + H2 + GreenMail) | 10 | **32** | 0 failures, 0 errors |
| **Итого** | **21** | **82** | **BUILD SUCCESS** |

Требование командного варианта — не менее 15 модульных и 4 интеграционных — перекрыто
с запасом.

### 6.2. Модульные тесты

| Класс | Кол-во | Что проверяется |
|---|---:|---|
| `JwtServiceTest` | 4 | выпуск/разбор токена, роль `MANAGER` в claims, отказ при коротком секрете, настроенный срок жизни |
| `RetryingEmailSenderTest` | 4 | успех с первой попытки, успех после retry, исчерпание попыток, `0` попыток трактуется как одна |
| `ObserverTest` | 2 | уведомление двух подписчиков и постановка рассылки в очередь после коммита |
| `PublicSurveyServiceTest` | 9 | отсутствие токена, повторное прохождение, `EXPIRED/COMPLETED`, до старта, после дедлайна, неактивный опрос, валидная ссылка |
| `ResultDataBuilderTest` | 7 | агрегация SCALE, распределение вариантов, текстовые ответы, анонимность, 360°-категории, пустые ответы |
| `ReportExporterFactoryTest` | 2 | выбор экспортёра по формату, ошибка для неизвестного формата |
| `ReportExportersTest` | 3 | сигнатуры DOCX (`PK`) и PDF (`%PDF`), кириллица в PDF |
| `ResultExportServiceTest` | 3 | удаление после успешного экспорта, сохранение при выключенном флаге, preview никогда не удаляет |
| `RetentionJobTest` | 4 | удаление после срока, сохранение внутри срока, глобальный default, `0` = бессрочно |
| `SurveyAccessPolicyTest` | 9 | HR/руководитель/сотрудник, автор, чужой опрос, управление vs просмотр, данные сотрудника, анонимный актор |
| `SurveyFactoryTest` | 3 | создание `READY` из шаблона с сохранением порядка, отказ без шаблона, копирование флагов вопросов |

Ключевые edge cases: просроченная ссылка, повторная отправка, неверный тип ответа,
шкала вне 1–10, дубли вариантов, пустой обязательный ответ, отсутствие прав, нулевой
retention, сбой SMTP.

### 6.3. Интеграционные тесты

| Класс | Кол-во | Сценарий |
|---|---:|---|
| `ApplicationTests` | 1 | контекст Spring Boot поднимается, БД доступна |
| `AuthApiIntegrationTest` | 6 | вход HR/руководителя/сотрудника, неверный пароль, `/auth/me`, отсутствие токена |
| `AutomationApiIntegrationTest` | 3 | создание правила, webhook создаёт опрос, неверный webhook-токен → 401 |
| `PublicSurveyApiIntegrationTest` | 4 | получение формы, успешная отправка, повторная отправка, просроченная ссылка |
| `ResultExportDeleteIntegrationTest` | 1 | реальный экспорт DOCX + физическое удаление опроса, ответов и приглашений |
| `ResultsApiIntegrationTest` | 5 | HR видит все, руководитель — только подчинённых, чужой опрос → 403, детализация, экспорт |
| `SurveyApiIntegrationTest` | 5 | создание, валидация темы и дат, запуск, статистика, удаление |
| `TemplateApiIntegrationTest` | 3 | создание шаблона с вопросами, архивирование, запрет для руководителя |
| `EmployeeImportApiIntegrationTest` | 3 | импорт XLSX, upsert, отчёт об ошибках |
| `InvitationEmailIntegrationTest` | 1 | реальная SMTP-отправка через GreenMail: письмо приходит получателю, ссылка `/take/{token}` открывает форму, ответы сохраняются, `MailLog` = `SENT`, приглашение → `COMPLETED` |

Интеграционные тесты работают на H2 в режиме `MODE=PostgreSQL`, поэтому SQL и каскадные
удаления проверяются приближённо к production. Отдельно проверен реальный порядок
удаления: ответы → приглашения → опрос; это выявило и позволило исправить ошибку
`FK answers.question_id` при каскадном удалении вопросов.

### 6.4. Как запустить

```powershell
cd backend/Backend-Directum
$env:JAVA_HOME='C:\Program Files\Java\jdk-25.0.2'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd test
```

```powershell
cd frontend
npm.cmd run build
```

---

## 7. Развёртывание

### 7.1. Состав стенда

| Сервис | Образ / сборка | Порт | Особенности |
|---|---|---|---|
| `db` | `postgres:16-alpine` | 5432 | named volume `directum-db`, `pg_isready` healthcheck |
| `mailpit` | `axllent/mailpit:v1.35.1` | 1025 (SMTP), 8025 (UI) | локальный SMTP-сервер для демонстрации рассылки; письма видны в <http://localhost:8025> |
| `backend` | `backend/Backend-Directum/Dockerfile` | 8080 (внутренний) | multi-stage Maven → JRE 21 Alpine, non-root user, `/health` healthcheck |
| `frontend` | `frontend/Dockerfile` | 8081 → 80 | multi-stage Node → nginx, SPA fallback, proxy `/api/` → `backend:8080/` |

`docker-compose.yml` передаёт backend переменные `SPRING_DATASOURCE_*`, `APP_JWT_SECRET`,
`APP_PUBLIC_BASE_URL`, `APP_MAIL_ENABLED`, `APP_MAIL_FROM`, `SPRING_MAIL_*`, `APP_SEED_ENABLED`.
По умолчанию рассылка включена и идёт в Mailpit (`SPRING_MAIL_HOST=mailpit`,
`SPRING_MAIL_PORT=1025`). Для реального корпоративного SMTP достаточно переопределить
`SPRING_MAIL_HOST/PORT/USERNAME/PASSWORD/AUTH/STARTTLS` и `APP_MAIL_FROM` в `.env`.
Секреты вынесены в `.env.example`; в репозиторий реальные секреты не попадают.

### 7.2. Запуск

```bash
cp .env.example .env    # при необходимости изменить секрет и URL
docker compose up -d --build
```

Проверено на стенде:

* `docker compose build` — оба образа собраны;
* `docker compose up -d` — все контейнеры `healthy`;
* `GET http://localhost:8081/health` → `{"status":"UP","database":"UP"}`;
* `GET http://localhost:8081/` → `200`, отдаётся React SPA;
* `POST http://localhost:8081/api/auth/login` → `200`, роль `HR` (nginx корректно
  проксирует API);
* `POST /api/surveys/{id}/launch` с `sendEmails=true` → письмо реально доставлено в SMTP
  (Mailpit, <http://localhost:8025>), получатель и тема совпадают, `MailLog` = `SENT`;
* ссылка `http://localhost:8081/take/{token}` из письма открывается в браузере (`200`,
  SPA), публичная форма загружается, после отправки ответов приглашение становится
  `COMPLETED`, повторное открытие ссылки → `403`.

### 7.3. Локальная разработка

```bash
# backend: H2 in-memory, seed-данные, http://localhost:8080
cd backend/Backend-Directum && ./mvnw spring-boot:run

# frontend: Vite dev server, proxy /api → localhost:8080
cd frontend && npm run dev
```

Демо-пользователи (пароль `Password123!`): `hr@directum.ru`, `manager@directum.ru`,
`ivanov@directum.ru`, `petrova@directum.ru`, `sidorov@directum.ru`.

---

## 8. Сценарий видео-демонстрации

Видео должно показать соответствие Must-have требованиям ЛР 1. Рекомендуемая
последовательность (12–14 минут):

1. **Вход HR** (`hr@directum.ru`) — дашборд опросов, статусы, поиск. *(FR-02, FR-09)*
2. **Импорт сотрудников**: скачать шаблон Excel, загрузить файл, показать отчёт
   «добавлено/обновлено/ошибки». *(FR-05)*
3. **Шаблоны**: создать шаблон с вопросами всех 5 типов. *(FR-03)*
4. **Создание опроса** из шаблона, проверка валидации (тема < 3 символов, дата окончания
   раньше начала). *(FR-02)*
5. **Запуск опроса**: выбрать участников, увидеть количество приглашений. *(FR-04)*
6. **Журнал рассылки** и статистика: `INVITED/SENT/COMPLETED`, проценты. *(FR-04, FR-15, FR-23)*
7. **Письмо в Mailpit** (<http://localhost:8025>): показать реальное письмо с темой,
   дедлайном и ссылкой `/take/{token}`. *(FR-04)*
8. **Прохождение**: открыть ссылку из письма в приватном окне, заполнить форму, отправить,
   увидеть подтверждение. *(FR-01)*
9. **Повторное открытие ссылки** — сообщение «Вы уже прошли опрос». *(FR-01)*
10. **Истечение срока**: показать просроченную ссылку/опрос в статусе `EXPIRED`,
    недоступность формы. *(FR-14)*
11. **Результаты**: HR видит все, руководитель — только подчинённых; прямой запрос
    чужого опроса возвращает `403`. *(FR-09, NFR-01)*
12. **Экспорт** DOCX и PDF (кириллица, группировка), затем **«Экспортировать и удалить»**:
    файл скачан, опрос исчез, ссылка недействительна, в аудите запись. *(FR-10, FR-11)*
13. **Автоматизация**: правило по событию, вызов webhook, создание опроса; запуск
    `auto-survey`/`expiry`/`retention` из настроек. *(FR-06 – FR-08, FR-12)*
14. **Развёртывание**: `docker compose up -d`, `/health`, вход через nginx. *(NFR-03, NFR-04)*

---

## 9. Работа с ИИ-агентом

Агент использовался для генерации каркаса, рефакторинга, тестов и поиска дефектов.
Примеры постановок и корректировок:

1. **Структура модульного монолита.**
   Промпт: «Разложи Spring Boot-проект по доменным пакетам controller/service/repository/domain;
   убери циклические зависимости между survey и participation».
   Результат: агент предложил прямое внедрение репозитория приглашений в сервис опросов.
   Корректировка: введён порт `ParticipationCleanupPort` и фасады чтения, зависимости
   направлены в одну сторону.

2. **Экспорт с удалением.** Промпт: «Сгенерируй файл, и только после успешной генерации
   удали опрос и связанные данные; при ошибке ничего не удаляй».
   Агент реализовал bulk-delete, но интеграционный тест выявил нарушение FK
   `answers.question_id` при каскадном удалении вопросов. Дефект найден именно тестом;
   удаление переписано на упорядоченные entity-delete с `flush()` после ответов и
   приглашений.

3. **Импорт Excel.** Промпт: «Поддержи русские заголовки шаблона и неупорядоченные строки».
   Агент добавил алиасы `ФИО`, `ID сотрудника`, `Дата найма`/`Дата приёма`, двухфазное
   сохранение подразделений и обнаружение циклов; тест `EmployeeImportApiIntegrationTest`
   подтвердил upsert.

4. **PDF с кириллицей.** Промпт: «Сделай PDF с русским текстом».
   Первая версия падала на шрифте; добавлен `NotoSans-Regular.ttf` с identity-H и
   fallback на Cp1251, тест проверяет сигнатуру `%PDF` и отсутствие исключений.

5. **Тесты.** Промпт: «Напиши интеграционные тесты на публичное прохождение и RBAC».
   Агент сначала проверял только HTTP-статус; добавлены проверки изменения статуса
   приглашения на `COMPLETED`, изоляция тестовых данных и собственный запущенный опрос
   для каждого теста, чтобы убрать зависимость от порядка.

Во всех случаях агент ускорял черновик, но итоговые решения проверялись тестами,
чтением кода и ручными сценариями; найденные дефекты исправлялись вручную.

---

## 10. История коммитов

История репозитория показывает развитие от ЛР 1 к ЛР 3. В рамках финализации
подготовлены отдельные коммиты:

1. `feat(backend): modular monolith implementation (survey, participation, results, automation)`
2. `feat(frontend): React SPA with HR, manager and public survey flows`
3. `test: 48 unit and 32 integration tests`
4. `feat(deploy): Docker Compose, nginx and healthchecks`
5. `feat(mail): SMTP delivery with Mailpit demo stack`
6. `docs(lab3): report, GoF patterns and sequence diagrams`

---

## 11. Выводы

Прототип доведён до рабочего состояния: 100 % Must-have требований ЛР 1 реализованы и
проверены, архитектура ЛР 2 видна в структуре пакетов, направлении зависимостей,
портах между модулями, RBAC и инфраструктуре развёртывания. В отчёте разобраны три паттерна GoF — Decorator, Observer и Bridge. Тестовый набор
(82 теста) покрывает как чистые правила, так и сквозные HTTP-сценарии на H2; Docker-стенд с PostgreSQL, nginx и React SPA поднят и
проверен. Отклонения от ЛР 2 (Flyway, refresh-JWT, версии фреймворков) зафиксированы и
обоснованы; они не влияют на Must-have функциональность и намечены к устранению в
следующей итерации.
