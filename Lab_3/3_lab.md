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
* в коде применены 6 паттернов GoF: Strategy, Factory Method (две реализации),
  Template Method, Decorator, Chain of Responsibility, Observer;
* backend: 80 автоматических тестов (48 модульных + 32 интеграционных), все проходят;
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
│   ├── src/test/java/...           # 48 unit + 32 integration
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
| Прохождение | `participation` | приглашения, ответы, публичные ссылки | `InvitationService`, `AnswerService`, `InvitationAccessService` |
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
* `notification` подписывается на события `participation` через Spring Events, а не
  вызывает email-сервис из транзакции сохранения ответов.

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
| **FR-01** | Публичная ссылка `/take/{token}`: токен ищется в БД, проверяются статус приглашения, статус и даты опроса; повторное прохождение и просрочка блокируются с `403`; после отправки — экран подтверждения | `PublicSurveyController`, `PublicSurveyService`, `InvitationAccessService`, `InvitationChecks`, `TakeSurveyPage.tsx` | `PublicSurveyApiIntegrationTest` (4), `InvitationChecksTest` (9) |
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
| **FR-14** | Просроченный опрос нельзя открыть и сохранить ответы; `ExpiryJob` переводит опрос в `EXPIRED`, а ожидающие приглашения — в `EXPIRED`; напоминания не уходят после дедлайна | `InvitationChecks.DeadlineCheck`, `SurveyStateCheck`, `ExpiryJob`, `ReminderJob`, `PublicSurveyService` | `InvitationChecksTest` (9), `PublicSurveyApiIntegrationTest` (4) |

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

Подробный разбор с фрагментами кода — в `docs/PATTERNS.md`. Ниже — сводка для защиты.

### 4.1. Strategy — правила доступа к результатам

**Проблема:** `/results` должен по-разному фильтровать данные для HR и руководителя.
**Решение:** интерфейс `ResultAccessStrategy` с методами `supports`, `visibleEmployeeIds`,
`canAccessSurvey`; реализации `HrResultAccessStrategy` (без ограничений) и
`ManagerResultAccessStrategy` (обход подчинённых); `ResultAccessStrategyResolver`
выбирает стратегию по роли. `ResultsService` работает только с интерфейсом.

**Что даёт:** новая роль или правило видимости — новый класс, а не правка сервиса.
Закрывает FR-09 и NFR-01.

**Зачем нужен.** Видимость результатов — самостоятельное изменяемое правило, а не деталь
построения отчёта. HR должен видеть все опросы, руководитель — только те, где он автор,
является оцениваемым или среди приглашённых есть его подчинённые, а сотрудник не должен
видеть агрегированные результаты вообще. `ResultAccessStrategy` описывает это семейство
правил одним контрактом: `supports(role)` выбирает применимую стратегию,
`visibleEmployeeIds(actor)` возвращает `null` для HR (без ограничений) либо множество ID
подчинённых, а `canAccessSurvey(...)` проверяет доступ к конкретному опросу.
`ResultsService` вызывает только эти методы и не содержит ветвлений по роли.

**Почему без него не обойтись.**
- Если разнести проверки по `ResultsService`, контроллерам и экспорту, достаточно забыть
  фильтр в одном из путей (`list`, `detail`, `export`) — и руководитель получит чужие
  данные. Это прямое нарушение FR-09 и NFR-01, а не косметический дефект.
- Список, детализация и экспорт проходят через один и тот же `canAccessSurvey` и
  `visibleEmployeeIds`, поэтому файл не может содержать больше данных, чем разрешено на
  экране: экспорт начинается с `detail(...)`, который выполняет ту же проверку.
- Новая роль или правило (например, «наставник видит только своих mentee») добавляется
  новым классом и регистрацией в `ResultAccessStrategyResolver`, а не правкой работающего
  сервиса. Иначе каждая роль требовала бы изменения и повторного тестирования всех
  сценариев результатов.
- Стратегию легко подменить в тесте и проверить границы видимости; в
  `ResultsApiIntegrationTest` отдельно проверяется, что руководитель не видит чужой опрос.

### 4.2. Factory Method — экспорт и создание опроса

**Экспорт:** `ReportExporter` — продукт, `DocxReportExporter` и `PdfReportExporter` —
конкретные продукты, `ReportExporterFactory` собирает их в `EnumMap` по формату.
`ResultExportService` не знает про POI/OpenPDF.

**Создание опроса:** `SurveyFactory.createFromTemplate(...)` — единая точка создания
опроса из шаблона: копирует вопросы, выставляет `READY`, цель 360°, ключ идемпотентности.
Фабрику используют автосоздание (`AutomationSurveyCreator`) и наполнение демо-данных
(`DataSeeder`); ручное создание в `SurveyService` собирает опрос из DTO, но обязано
придерживаться тех же инвариантов.

**Что даёт:** добавление формата или сценария создания не затрагивает клиентов фабрики.
Закрывает FR-10, FR-06/FR-08.

**Зачем нужна фабрика экспортёров.** Сценарий «экспортировать и удалить» опасен тем, что
после генерации файла данные физически удаляются. Если бы `ResultExportService` сам
выбирал между PDF и DOCX через `if/else` и напрямую зависел от POI и OpenPDF, добавление
третьего формата затрагивало бы тот же метод, который удаляет опрос, — риск сломать FR-11
при изменении FR-10. `ReportExporterFactory` отделяет выбор алгоритма от сценария: сервис
получает готовый `ReportExporter` по формату и вызывает только `export(detail)`, а
неизвестный формат централизованно превращается в `400`. Зависимости на библиотеки
форматов остаются внутри экспортёров, поэтому замена POI/OpenPDF не затрагивает
бизнес-логику.

**Зачем нужна фабрика опросов.** `SurveyFactory.createFromTemplate(...)` фиксирует
инварианты создания: проверяет наличие шаблона, копирует вопросы в порядке `orderIndex`
с перенумерацией, выставляет `READY`, `deleteAfterExport`, цель 360° и `automationKey`.
Без неё каждый новый сценарий (автосоздание, импорт, демо-данные) повторял бы эту сборку.
Рассинхронизация означала бы опросы без вопросов или с нарушенным порядком, отсутствие
`automationKey` ломало бы идемпотентность и порождало дубли, а разный `deleteAfterExport`
давал бы разное поведение удаления после экспорта. Фабрика держит эти правила в одном
месте, поэтому `SurveyFactoryTest` проверяет именно тот результат, который получит любой
клиент фабрики.

### 4.3. Template Method — фоновые задачи

`AbstractScheduledJob.runGuarded()` задаёт скелет: замер времени → `execute()` →
логирование успеха/ошибки. Подклассы `ReminderJob`, `ExpiryJob`, `RetentionJob`,
`AutoSurveyJob` реализуют только `name()` и `execute()`.

**Что даёт:** единая отказоустойчивость и логирование (NFR-03); ошибка одной задачи не
останавливает планировщик.

**Зачем нужен.** У всех регламентных заданий общая «обвязка»: замерить время, вызвать
полезную работу, залогировать результат и не дать исключению остановить планировщик.
Различается только сама работа. `AbstractScheduledJob.runGuarded()` фиксирует этот
скелет, а `ReminderJob`, `ExpiryJob`, `RetentionJob` и `AutoSurveyJob` реализуют только
`name()` и `execute()`. Те же методы `run()` вызываются и по cron, и вручную из
`JobAdminController`, поэтому ручной запуск получает ту же защиту.

**Почему без него не обойтись.**
- Если каждый job пишет собственный `try/catch` и логирование, новый job легко добавить
  без обработки ошибок. Исключение в `@Scheduled`-методе уйдёт в общий обработчик Spring
  без контекста задания (`name`, `processed`, `durationMs`), а часть заданий может вообще
  не логировать результат — это нарушение NFR-03.
- Единый формат лога (`job`, `processed`, `durationMs`) позволяет сравнивать задания и
  замечать деградацию; при копировании кода формат неизбежно разъедется.
- Добавление задания — это новый подкласс с `name()`/`execute()` и `@Scheduled`-методом,
  вызывающим `runGuarded()`; базовый класс и остальные задания не меняются.
- Шаблонный метод уместен потому, что порядок шагов фиксирован, а вариативна только
  полезная работа. В отличие от Strategy, здесь изменение идёт через наследование, и
  базовый класс контролирует последовательность «замер → работа → лог».

### 4.4. Decorator — retry для email

`EmailSender` — компонент; `SmtpEmailSender` и `LoggingEmailSender` — конкретные
компоненты; `RetryingEmailSender` оборачивает любой из них и повторяет отправку до
`maxAttempts`. Сборка в `EmailConfig`:

```java
EmailSender base = properties.getMail().isEnabled()
        ? new SmtpEmailSender(mailSender, properties.getMail().getFrom())
        : new LoggingEmailSender();
return new RetryingEmailSender(base, maxAttempts, retryDelayMs);
```

**Что даёт:** retry-политика не «протекает» в бизнес-логику; после исчерпания попыток
`EmailService` фиксирует `FAILED` и оставляет приглашение для повторной отправки.

### 4.5. Chain of Responsibility — проверка ссылки

`InvitationAccessService` строит цепочку: `TokenResolvedCheck` → `NotCompletedCheck` →
`SurveyStateCheck` → `StartDateCheck` → `DeadlineCheck`. Каждое звено либо выбрасывает
`ApiException.forbidden(...)`, либо передаёт управление дальше.

**Что даёт:** одинаковые проверки для `GET` и `POST` публичного прохождения, разный
текст ошибок, простое добавление нового условия. Закрывает FR-01 и FR-14.

### 4.6. Observer — события запуска и завершения

`SurveyLaunchService` и `AnswerService` публикуют `SurveyLaunchedEvent` и
`InvitationCompletedEvent` через `ApplicationEventPublisher`. Подписчики:
`SurveyLaunchEmailListener` (`@TransactionalEventListener(AFTER_COMMIT)` + `@Async`),
`SurveyCompletionListener`, `AuditEventListener`.

**Что даёт:** письма уходят только после коммита, сбой SMTP не откатывает запуск или
ответы; завершение последнего приглашения переводит опрос в `COMPLETED` без жёсткой
связи сервисов. Закрывает FR-04, FR-15, NFR-03.

---

## 5. UML-диаграммы последовательности

Для команды из двух человек требовались две диаграммы; дополнительно приведена третья —
для сценария экспорта с удалением, так как он наиболее показателен для FR-11.

### 5.1. Запуск опроса и email-рассылка (FR-04, FR-15)

![Диаграмма последовательности: запуск опроса](./diagrams/seq-survey-launch.png)

Исходник диаграммы: `diagrams/seq-survey-launch.mmd` (Mermaid), растровая версия — PNG.

```mermaid
sequenceDiagram
    autonumber
    actor HR
    participant UI as React SPA
    participant API as SurveyController
    participant Launch as SurveyLaunchService
    participant Inv as InvitationService
    participant DB as Survey/Invitation Repository
    participant Bus as ApplicationEventPublisher
    participant Listener as SurveyLaunchEmailListener
    participant Mail as EmailService
    participant Sender as RetryingEmailSender
    participant SMTP as SmtpEmailSender
    participant Log as MailLogRepository

    HR->>UI: Выбирает участников и нажимает «Запустить»
    UI->>API: POST /surveys/{id}/launch
    API->>Launch: launch(id, request, actor)
    Launch->>DB: проверка статуса DRAFT/READY и наличия вопросов
    Launch->>Inv: createForSurvey(survey, participants)
    Inv->>DB: save invitations (INVITED, UUID-токены)
    Launch->>DB: survey.status = ACTIVE
    Launch->>Bus: publish SurveyLaunchedEvent(invitationIds, sendEmails)
    Note over Bus,Listener: подписка срабатывает после COMMIT
    Bus-->>Listener: onSurveyLaunched(event)
    loop по каждому приглашению
        Listener->>Mail: sendInvitation(invitationId)
        Mail->>Sender: send(message)
        Sender->>SMTP: попытка отправки
        alt SMTP недоступен
            Sender->>Sender: повтор до maxAttempts
        end
        Sender-->>Mail: успех / исключение
        Mail->>Log: save MailLog(SENT/FAILED, type=INVITATION)
        Mail->>DB: invitation.status = SENT
    end
    Launch-->>API: LaunchResponse(invitationsGenerated)
    API-->>UI: 200 OK
    UI-->>HR: «Опрос запущен, приглашений: N»
```

**Ход сценария (номера совпадают с автонумерацией на диаграмме):**

1. HR выбирает участников и нажимает «Запустить» в интерфейсе.
2. SPA отправляет `POST /surveys/{id}/launch`.
3. Контроллер передаёт управление `SurveyLaunchService.launch(...)`.
4. Сервис проверяет, что опрос находится в `DRAFT`/`READY` и содержит вопросы.
5. Для выбранных участников вызывается `InvitationService.createForSurvey(...)`.
6. Приглашения сохраняются со статусом `INVITED` и уникальными UUID-токенами.
7. Опрос переводится в статус `ACTIVE`.
8. Публикуется `SurveyLaunchedEvent` со списком приглашений и флагом рассылки.
9. Подписчик получает событие только после коммита транзакции — это фиксирует блок `Note`.
10. В цикле по приглашениям `EmailService` начинает отправку конкретного письма.
11. Письмо передаётся в `RetryingEmailSender`.
12. Декоратор выполняет попытку отправки через `SmtpEmailSender`.
13. Если SMTP недоступен, попытка повторяется до `maxAttempts` — это ветка `alt`.
14. Результат (успех или исключение) возвращается в `EmailService`.
15. В `MailLog` сохраняется запись `SENT` или `FAILED` с типом `INVITATION`.
16. При успехе приглашение переводится в `SENT`; при ошибке остаётся в `INVITED`.
17. После обработки приглашений сервис возвращает `LaunchResponse`.
18. API отвечает `200 OK`.
19. SPA показывает HR сообщение «Опрос запущен, приглашений: N».

Пункты 10–16 повторяются для каждого приглашения (блок `loop`), а пункт 13 выполняется только при сбое SMTP. На диаграмме ответ (17–19) показан после рассылки; в коде подписчик асинхронный, поэтому HTTP-ответ может вернуться раньше, чем завершится отправка последнего письма. Статусы `MailLog` и приглашений при этом обновятся независимо.

### 5.2. Прохождение опроса сотрудником (FR-01, FR-14, FR-15)

![Диаграмма последовательности: прохождение опроса](./diagrams/seq-participation.png)

Исходник диаграммы: `diagrams/seq-participation.mmd` (Mermaid), растровая версия — PNG.

```mermaid
sequenceDiagram
    autonumber
    actor Employee as Сотрудник
    participant Browser as Браузер (TakeSurveyPage)
    participant API as PublicSurveyController
    participant Public as PublicSurveyService
    participant Access as InvitationAccessService
    participant Chain as InvitationChecks
    participant Answer as AnswerService
    participant Inv as InvitationService
    participant DB as Answer/Invitation Repository
    participant Bus as ApplicationEventPublisher
    participant Completion as SurveyCompletionListener

    Employee->>Browser: Открывает ссылку /take/{token}
    Browser->>API: GET /public/surveys/take/{token}
    API->>Public: get(token)
    Public->>Access: requireAvailable(token)
    Access->>Chain: TokenResolved → NotCompleted → SurveyState → StartDate → Deadline
    alt токен не найден / пройден / истёк / опрос не активен
        Chain-->>Access: ApiException.forbidden
        Access-->>API: 403
        API-->>Browser: сообщение об ошибке
    else проверки пройдены
        Chain-->>Access: ok
        Access-->>Public: Invitation
        Public-->>API: вопросы опроса
        API-->>Browser: 200 PublicSurveyDto
        Employee->>Browser: Заполняет форму и отправляет
        Browser->>API: POST /public/surveys/take/{token}
        API->>Answer: submit(token, answers)
        Answer->>Access: requireAvailable(token) — повторная проверка
        Answer->>Answer: валидация типов, обязательности, вариантов
        Answer->>DB: save answers
        Answer->>Inv: markCompleted(invitation)
        Inv->>DB: invitation.status = COMPLETED
        Answer->>Bus: publish InvitationCompletedEvent
        Bus-->>Completion: onInvitationCompleted(event)
        Completion->>DB: если pending = 0 → survey.status = COMPLETED
        Answer-->>API: SubmitResponse
        API-->>Browser: 200 «Ответы сохранены»
        Browser-->>Employee: экран подтверждения
    end
```

**Ход сценария (номера совпадают с автонумерацией на диаграмме):**

1. Сотрудник открывает ссылку `/take/{token}` из письма.
2. Браузер запрашивает `GET /public/surveys/take/{token}`.
3. Контроллер вызывает `PublicSurveyService.get(token)`.
4. Сервис запрашивает доступ через `InvitationAccessService.requireAvailable(token)`.
5. `InvitationChecks` последовательно проверяет токен, отсутствие завершения, состояние опроса, дату старта и дедлайн.
6. **Ветка ошибки (`alt`):** любая неуспешная проверка приводит к `ApiException.forbidden`.
7. Исключение преобразуется в HTTP-ответ `403`.
8. Браузер получает сообщение об ошибке; данные опроса не раскрываются.
9. **Успешная ветка (`else`):** все проверки пройдены, цепочка возвращает `ok`.
10. `InvitationAccessService` возвращает найденное приглашение.
11. `PublicSurveyService` формирует DTO с вопросами опроса.
12. Браузер получает `200` и `PublicSurveyDto`.
13. Сотрудник заполняет форму и нажимает «Отправить».
14. Браузер отправляет `POST /public/surveys/take/{token}`.
15. Контроллер вызывает `AnswerService.submit(token, answers)`.
16. Доступность приглашения проверяется повторно — защита от повторной отправки и гонок.
17. Ответы валидируются по типам, обязательности и допустимым вариантам.
18. Ответы сохраняются в БД.
19. Приглашение помечается завершённым через `InvitationService.markCompleted(...)`.
20. В БД фиксируется статус `COMPLETED`.
21. Публикуется `InvitationCompletedEvent`.
22. Подписчик `SurveyCompletionListener` получает событие.
23. Если незавершённых приглашений не осталось, опрос переводится в `COMPLETED`.
24. `AnswerService` возвращает `SubmitResponse`.
25. API отвечает `200` с сообщением «Ответы сохранены».
26. Браузер показывает сотруднику экран подтверждения.

Пункты 6–8 и 9–26 — взаимоисключающие ветки. Если повторная проверка на шаге 16 не пройдена (например, ссылку уже использовали в параллельном запросе), сотрудник получит такой же `403`, как в ветке 6–8.

### 5.3. Экспорт с удалением (FR-10, FR-11)

![Диаграмма последовательности: экспорт с удалением](./diagrams/seq-export-delete.png)

Исходник диаграммы: `diagrams/seq-export-delete.mmd` (Mermaid), растровая версия — PNG.

```mermaid
sequenceDiagram
    autonumber
    actor HR
    participant UI as ResultsPage
    participant API as ResultController
    participant Export as ResultExportService
    participant Results as ResultsService
    participant Strategy as ResultAccessStrategy
    participant Factory as ReportExporterFactory
    participant Doc as Pdf/DocxReportExporter
    participant Delete as SurveyDeletionService
    participant Cleanup as ParticipationCleanupService
    participant DB as Survey/Invitation/Answer Repository
    participant Audit as AuditService

    HR->>UI: «Экспортировать и удалить» (PDF/DOCX)
    UI->>API: POST /results/{surveyId}/export?format=PDF&delete=true
    API->>Export: export(surveyId, format, true, actor)
    Export->>Results: detail(surveyId, actor)
    Results->>Strategy: resolve(actor) + canAccessSurvey(...)
    alt нет прав
        Strategy-->>Results: false
        Results-->>Export: ApiException.forbidden
        Export-->>API: 403
    else права есть
        Results-->>Export: SurveyResultDetail
        Export->>Factory: get(format)
        Factory-->>Export: ReportExporter
        Export->>Doc: export(detail)
        Doc-->>Export: byte[] (файл в памяти)
        Export->>Delete: delete(surveyId, "EXPORTED")
        Delete->>Cleanup: deleteAllForSurvey(surveyId)
        Cleanup->>DB: delete answers → flush
        Cleanup->>DB: delete invitations → flush
        Delete->>DB: delete survey (cascade questions)
        Delete->>Audit: record SURVEY_DELETED
        Export-->>API: ExportFile(content, filename)
        API-->>UI: 200 + Content-Disposition
        UI-->>HR: файл скачан, опрос удалён
    end
```

**Ход сценария (номера совпадают с автонумерацией на диаграмме):**

1. HR нажимает «Экспортировать и удалить» и выбирает формат PDF или DOCX.
2. SPA вызывает `POST /results/{surveyId}/export?format=PDF&delete=true`.
3. Контроллер передаёт запрос в `ResultExportService.export(...)`.
4. Сервис сначала запрашивает детализацию через `ResultsService.detail(...)`.
5. `ResultsService` определяет политику доступа через `ResultAccessStrategy` и проверяет права.
6. **Ветка «нет прав» (`alt`):** стратегия возвращает `false`.
7. `ResultsService` выбрасывает `ApiException.forbidden`.
8. API возвращает `403`; экспорт и удаление не выполняются.
9. **Ветка «права есть» (`else`):** `ResultsService` возвращает `SurveyResultDetail`.
10. `ResultExportService` запрашивает экспортёр по формату у `ReportExporterFactory`.
11. Фабрика возвращает нужную реализацию — `PdfReportExporter` или `DocxReportExporter`.
12. Экспортёр формирует документ по детализации результатов.
13. Документ возвращается как `byte[]`: файл собирается в памяти.
14. Только после успешной генерации вызывается `SurveyDeletionService.delete(...)`.
15. Удаление связанных данных делегируется `ParticipationCleanupService`.
16. Сначала удаляются ответы, затем выполняется `flush`.
17. Затем удаляются приглашения, снова выполняется `flush`.
18. После этого удаляется сам опрос; вопросы удаляются каскадно.
19. В аудит записывается событие `SURVEY_DELETED`.
20. `ResultExportService` возвращает файл и имя файла.
21. API отдаёт `200` с заголовком `Content-Disposition`.
22. Браузер скачивает файл, HR видит, что опрос удалён.

Порядок шагов 12–14 принципиален: сначала файл, потом удаление. Если генерация на шагах 12–13 завершится ошибкой, шаги 14–19 не выполнятся и данные останутся в системе. Шаги 16–18 обеспечивают корректный порядок удаления с учётом внешних ключей.

---

## 6. Тестирование

### 6.1. Общая статистика

| Тип | Классов | Тестов | Результат |
|---|---|---|---|
| Модульные (JUnit 5 + Mockito/AssertJ) | 10 | **48** | 0 failures, 0 errors |
| Интеграционные (`@SpringBootTest` + MockMvc + H2 + GreenMail) | 10 | **32** | 0 failures, 0 errors |
| **Итого** | **20** | **80** | **BUILD SUCCESS** |

Требование командного варианта — не менее 15 модульных и 4 интеграционных — перекрыто
с запасом.

### 6.2. Модульные тесты

| Класс | Кол-во | Что проверяется |
|---|---:|---|
| `JwtServiceTest` | 4 | выпуск/разбор токена, роль `MANAGER` в claims, отказ при коротком секрете, настроенный срок жизни |
| `RetryingEmailSenderTest` | 4 | успех с первой попытки, успех после retry, исчерпание попыток, `0` попыток трактуется как одна |
| `InvitationChecksTest` | 9 | отсутствие токена, повторное прохождение, `EXPIRED/COMPLETED`, до старта, после дедлайна, неактивный опрос, валидная ссылка |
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
портах между модулями, RBAC и инфраструктуре развёртывания. В коде применены шесть
паттернов GoF, каждый — в месте реального изменения поведения, а не для демонстрации
ради демонстрации. Тестовый набор (80 тестов) покрывает как чистые правила, так и
сквозные HTTP-сценарии на H2; Docker-стенд с PostgreSQL, nginx и React SPA поднят и
проверен. Отклонения от ЛР 2 (Flyway, refresh-JWT, версии фреймворков) зафиксированы и
обоснованы; они не влияют на Must-have функциональность и намечены к устранению в
следующей итерации.
