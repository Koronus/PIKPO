# Корпоративная платформа внутренних опросов Directum

Учебный прототип сервиса внутренних опросов для ООО «Директум»: опросы 360°, шаблоны,
импорт оргструктуры из Excel, автоматизация по HR-событиям, разграничение доступа
HR/руководитель, экспорт в DOCX/PDF с удалением данных после выгрузки.

Документация курса:

- `Lab_1/1_lab.md` — концепция, требования, MoSCoW.
- `Lab_2/2_lab.md` — архитектура, ER-модель, API, ADR.
- `Lab_3/3_lab.md` — отчёт о финализации, покрытие требований, тесты, диаграммы.
- `docs/PATTERNS.md` — разбор паттернов GoF в коде.

## Стек

| Слой | Технологии |
|---|---|
| Backend | Java 21, Spring Boot 4.0.6, Spring Web MVC, Spring Data JPA, Spring Security (JWT), Bean Validation |
| Frontend | React 19, TypeScript, React Router 7, MUI 9, Vite 8 |
| БД | PostgreSQL 16 (Docker), H2 (dev/тесты) |
| Документы | Apache POI (Excel, DOCX), OpenPDF (PDF) |
| Почта | Spring Mail, SMTP, GreenMail (тесты), Mailpit (демо) |
| Инфраструктура | Docker, Docker Compose, nginx |

## Быстрый запуск (Docker)

```bash
cp .env.example .env
docker compose up -d --build
```

- Приложение: <http://localhost:8081>
- Health-check: <http://localhost:8081/health>
- API через nginx: `http://localhost:8081/api/...`
- Почта (Mailpit): <http://localhost:8025> — сюда приходят все письма с приглашениями

Демо-пользователи (пароль `Password123!`):

| Email | Роль |
|---|---|
| `hr@directum.ru` | HR |
| `manager@directum.ru` | MANAGER |
| `ivanov@directum.ru` | EMPLOYEE |
| `petrova@directum.ru` | EMPLOYEE |
| `sidorov@directum.ru` | EMPLOYEE |

## Почта (FR-04)

Рассылка включена по умолчанию и работает через SMTP:

- в Docker Compose поднимается **Mailpit** — локальный SMTP-сервер с веб-интерфейсом
  <http://localhost:8025>; backend отправляет письма на `mailpit:1025`;
- после запуска опроса с включённой рассылкой письмо появляется в Mailpit, а ссылка в нём
  ведёт на публичную форму `http://localhost:8081/take/{token}`;
- исход отправки фиксируется в `MailLog` (`SENT`/`FAILED`), статус приглашения меняется на
  `SENT`, после прохождения — на `COMPLETED`.

Подключение реального SMTP (корпоративный сервер или внешний провайдер) — через `.env`:

```dotenv
APP_MAIL_ENABLED=true
APP_MAIL_FROM=survey-bot@example.ru
APP_PUBLIC_BASE_URL=https://survey.example.ru

SPRING_MAIL_HOST=smtp.example.ru
SPRING_MAIL_PORT=587
SPRING_MAIL_USERNAME=survey-bot@example.ru
SPRING_MAIL_PASSWORD=change-me
SPRING_MAIL_AUTH=true
SPRING_MAIL_STARTTLS=true
```

`APP_PUBLIC_BASE_URL` должен быть адресом, доступным получателю письма, — из него
строится ссылка `/take/{token}`. Для dev без Docker можно запустить только Mailpit:

```bash
docker run --rm -p 1025:1025 -p 8025:8025 axllent/mailpit:v1.35.1
```

и указать `APP_MAIL_ENABLED=true`, `SPRING_MAIL_HOST=localhost`.

## Локальная разработка

Backend (H2 in-memory, seed-данные, <http://localhost:8080>):

```bash
cd backend/Backend-Directum
./mvnw spring-boot:run
```

Frontend (Vite, прокси `/api` → `localhost:8080`, <http://localhost:5173>):

```bash
cd frontend
npm install
npm run dev
```

## Тесты

```bash
cd backend/Backend-Directum
./mvnw test          # 48 unit + 32 integration = 80 tests
```

```bash
cd frontend
npm run build        # production-сборка SPA
```

## Структура

```text
backend/Backend-Directum/   # модульный монолит Spring Boot
  src/main/java/com/example/Backend/Directum/
    auth/ user/ survey/ template/ participation/ results/
    notification/ automation/ scheduler/ settings/ common/
frontend/                   # React SPA + nginx.conf + Dockerfile
docker-compose.yml          # PostgreSQL + Mailpit + backend + frontend
docs/PATTERNS.md            # GoF-паттерны
Lab_1/ Lab_2/ Lab_3/        # отчёты по лабораторным работам
```
