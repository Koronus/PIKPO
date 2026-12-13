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
| Инфраструктура | Docker, Docker Compose, nginx |

## Быстрый запуск (Docker)

```bash
cp .env.example .env
docker compose up -d --build
```

- Приложение: <http://localhost:8081>
- Health-check: <http://localhost:8081/health>
- API через nginx: `http://localhost:8081/api/...`

Демо-пользователи (пароль `Password123!`):

| Email | Роль |
|---|---|
| `hr@directum.ru` | HR |
| `manager@directum.ru` | MANAGER |
| `ivanov@directum.ru` | EMPLOYEE |
| `petrova@directum.ru` | EMPLOYEE |
| `sidorov@directum.ru` | EMPLOYEE |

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
./mvnw test          # 48 unit + 31 integration = 79 tests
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
docker-compose.yml          # PostgreSQL + backend + frontend
docs/PATTERNS.md            # GoF-паттерны
Lab_1/ Lab_2/ Lab_3/        # отчёты по лабораторным работам
```
