# EventHub

EventHub — веб-приложение для поиска событий и бронирования мест на конкретный показ. Посетители выбирают места на карте зала и покупают билеты, организаторы публикуют события и задают цены по зонам, администраторы ведут залы и управляют видимостью событий.

## Документация

- [Технический дизайн](docs/technical-design.md) — архитектура, модель данных, API, бизнес-логика бронирования, безопасность, развёртывание, тестирование и план разработки.

## Стек

| Часть | Технологии |
| --- | --- |
| Сервер | Java 21, Spring Boot 4.1, Spring Data JPA, Spring Security |
| База данных | PostgreSQL 17, миграции Flyway |
| Интерфейс | React 19, TypeScript, Vite, Tailwind CSS |
| Тесты | JUnit 5, MockMvc, Testcontainers, Vitest, React Testing Library, Playwright |
| CI | GitHub Actions |
| Запуск | Docker, Docker Compose |

## Как запустить

### Переменные окружения

Паролей и секретов в репозитории нет, значений по умолчанию у них тоже нет.

| Переменная | Обязательна | Назначение |
| --- | --- | --- |
| `SPRING_DATASOURCE_URL` | Да, но в Docker Compose уже задана | Адрес базы: `jdbc:postgresql://<хост>:5432/<база>` |
| `SPRING_DATASOURCE_USERNAME` | Да, но в Docker Compose уже задана | Пользователь базы |
| `SPRING_DATASOURCE_PASSWORD` | Да | Пароль базы. В Docker Compose с ним же создаётся сама база |
| `APP_JWT_SECRET` | Да | Секрет подписи сессий, не короче 32 байт |
| `APP_ADMIN_PASSWORD` | В боевом режиме, пока в базе нет администратора; в Docker Compose — всегда | Пароль первого администратора: от 12 символов, не больше 72 байт |
| `APP_ADMIN_EMAIL` | Нет | Email первого администратора, по умолчанию `admin@example.com` |
| `SPRING_PROFILES_ACTIVE` | Нет | Пусто — боевой режим, `dev` — режим разработки |
| `APP_COOKIE_SECURE` | Нет | `true`, если сайт открывается по HTTPS; по умолчанию `false` |
| `APP_PORT`, `POSTGRES_PORT` | Нет | Порты Docker Compose на вашем компьютере, по умолчанию 8080 и 5432 |

Для Docker Compose они лежат в файле `.env` в корне проекта. Файл в `.gitignore`, образец — `.env.example`:

```bash
cp .env.example .env          # Windows (PowerShell): Copy-Item .env.example .env
openssl rand -hex 32          # случайное значение; выполнить для каждой обязательной переменной
```

В Windows `openssl` есть в Git Bash.

### Два режима

| | Боевой (профиль не задан) | `dev` |
| --- | --- | --- |
| Залы и места | Есть | Есть |
| События и показы | Нет, их создают организаторы | Три учебных события |
| Аккаунты | Только администратор из `APP_ADMIN_PASSWORD` | Учебные администратор, организатор и покупатель |
| Swagger UI | Закрыт | `http://localhost:8080/swagger-ui.html` |

Базу от режима `dev` нельзя использовать в боевом: там учебные аккаунты. Flyway заметит чужую миграцию, и приложение не запустится. При смене `dev` на боевой режим начните с чистой базы: `docker compose down -v`.

### Docker — всё одной командой

Нужен Docker Desktop (на Windows — с WSL 2). Заполнить `.env` (см. выше) и выполнить из корня проекта:

```bash
docker compose up --build
```

Открыть `http://localhost:8080` — интерфейс и API на одном адресе. Compose поднимает PostgreSQL, ждёт его готовности и запускает приложение. Образ приложения собирается в три этапа: Node 24 собирает интерфейс, Maven с Java 21 собирает JAR вместе с ним (без тестов), запускается JAR на Java 21 JRE.

- По умолчанию это боевой режим, и каталог пуст. Чтобы увидеть учебные события, добавьте в `.env` строку `SPRING_PROFILES_ACTIVE=dev`.
- База лежит в именованном томе `postgres-data` и переживает перезапуск и пересборку. Начать с чистой базы: `docker compose down -v`.
- Пароль базы и пароль администратора действуют при первом запуске. Если поменять их в `.env` позже, в уже созданной базе они не изменятся.

### Сервер без Docker

Нужны JDK 21 или новее и PostgreSQL. Maven ставить не нужно: в папке `backend` есть Maven Wrapper. Базу проще всего взять из Compose (из корня проекта, `.env` заполнен):

```bash
docker compose up -d postgres
```

Затем запустить сервер в режиме `dev`. Файл `.env` сервер сам не читает, поэтому переменные задаются в терминале; пароль базы — тот же, что в `.env`:

```bash
cd backend
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/eventhub
export SPRING_DATASOURCE_USERNAME=eventhub
export SPRING_DATASOURCE_PASSWORD='<пароль базы из .env>'
export APP_JWT_SECRET="$(openssl rand -hex 32)"
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

В Windows (PowerShell) переменные задаются как `$env:APP_JWT_SECRET = "…"`, а запуск — `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"`.

Для боевого режима нужно ещё задать `APP_ADMIN_PASSWORD` и запустить без профиля: `./mvnw spring-boot:run`.

Сервер стартует на `http://localhost:8080`. Таблицы и начальные данные создаёт Flyway: миграции лежат в `backend/src/main/resources/db/migration`, учебные данные режима `dev` — в `db/dev`. Уже применённую миграцию менять нельзя, любая правка схемы — новый файл `V3__….sql`.

Проверка, что сервер работает:

```bash
curl http://localhost:8080/actuator/health
# {"groups":["liveness","readiness"],"status":"UP"}
```

В IntelliJ IDEA: открыть папку `backend` как Maven-проект и запустить класс `com.eventhub.EventHubApplication`. В конфигурации запуска указать Active profiles: `dev` и те же переменные в поле Environment variables.

### Интерфейс в режиме разработки

Нужен Node.js 24 LTS (Vite требует не ниже 20.19 или 22.12). Сервер должен работать на `localhost:8080`.

```bash
cd frontend
npm ci
npm run dev
```

Интерфейс открывается на `http://localhost:5173`, изменения в коде видны сразу. Запросы `/api` Vite пересылает на `http://localhost:8080`, поэтому браузер видит один адрес и cookie сессии работает без CORS. В `vite.config.ts` у прокси намеренно нет `changeOrigin`: с ним заголовок `Host` стал бы `localhost:8080`, `Origin` остался бы `localhost:5173`, и сервер отклонил бы вход с 403 (защита от CSRF, раздел 8 дизайна).

### Интерфейс из JAR

`npm run build` в папке `frontend` кладёт сборку в `backend/src/main/resources/static` (папка в `.gitignore`). После этого `./mvnw package` (Windows: `.\mvnw.cmd package`) собирает JAR, который отдаёт и API, и интерфейс. Переменные окружения — те же, что выше:

```bash
java -jar backend/target/eventhub-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

Адреса интерфейса вроде `/bookings` или `/events/…` сервер отдаёт как `index.html`, а маршрут выбирает React Router. Неизвестные адреса под `/api`, `/actuator` и Swagger отвечают JSON 404.

## Учётные записи и начальные данные

В любом режиме создаются два зала: Ala-Too Concert Hall (Бишкек, 116 мест) и Almaty Arts Theatre (Алматы, 76 мест), в каждом зоны Stalls и Balcony.

**Боевой режим.** При первом запуске создаётся один администратор: email из `APP_ADMIN_EMAIL`, пароль из `APP_ADMIN_PASSWORD`. Покупатели регистрируются сами, роль организатора выдаёт администратор на странице Users.

**Режим `dev`.** Дополнительно создаются:

- три учебных аккаунта: `admin@example.com`, `organizer@example.com` и `customer@example.com`;
- три опубликованных события, по одному в категориях `CONCERT`, `THEATRE` и `OTHER`;
- шесть показов с 11 декабря 2026 по 23 января 2027 с ценами для всех зон.

Паролей учебных аккаунтов в репозитории нет, в базе — только BCrypt-хеши. Свой пароль для них задаётся в своей базе `dev`:

```bash
docker compose exec postgres psql -U eventhub -d eventhub
```

```sql
CREATE EXTENSION IF NOT EXISTS pgcrypto;
UPDATE users SET password_hash = crypt('<свой пароль>', gen_salt('bf', 12)) WHERE email = 'organizer@example.com';
```

## Как запустить тесты

Сервер:

```bash
cd backend
./mvnw test                   # Windows (PowerShell): .\mvnw.cmd test
./mvnw verify                 # тесты и сборка JAR; Windows: .\mvnw.cmd verify
```

Нужен запущенный Docker: Testcontainers сам поднимает для тестов отдельный PostgreSQL и удаляет его после прогона, вашу базу тесты не трогают. Профиль и переменные окружения не нужны — ни локально, ни в CI. Отчёты лежат в `backend/target/surefire-reports`.

Интерфейс (Vitest и React Testing Library: карта мест, клавиатура, лимит 10 мест, 409 на оформлении):

```bash
cd frontend
npm test          # тесты
npm run lint      # линтер
npm run build     # проверка типов и сборка
```

Сквозные тесты (Playwright: Chromium, Firefox и WebKit) идут против запущенного приложения: регистрация и бронь двух мест, место, которое перехватил другой покупатель во время оформления (409), и занятое место на карте. Тестам нужны учебные события, поэтому приложение запускается в режиме `dev`: в `.env` должна быть строка `SPRING_PROFILES_ACTIVE=dev`, а база — чистая или уже от режима `dev`.

```bash
docker compose up --build        # в корне проекта; приложение на http://localhost:8080
cd frontend
npm ci
npx playwright install           # браузеры для тестов, один раз
npm run test:e2e
```

Один движок: `npx playwright test --project=chromium`. Другой адрес приложения — через переменную `E2E_BASE_URL`, например `E2E_BASE_URL=http://localhost:8081 npm run test:e2e`. Тесты регистрируют своих покупателей и отменяют свои брони, поэтому их можно гонять повторно на одной базе. Отчёт о падениях: `npx playwright show-report`.

GitHub Actions (`.github/workflows/ci.yml`) при каждом push запускает три задания: `mvnw verify` для сервера; линтер, тесты и сборку для интерфейса; E2E — поднимает PostgreSQL, собирает интерфейс и JAR, запускает JAR в режиме `dev` и прогоняет Playwright на трёх движках (при падении отчёт выгружается артефактом `playwright-report`). Паролей и секретов в файле нет: секрет сессий задание генерирует на каждый прогон.

## Источник требований

EventHub — Product Requirements Specification, версия 1.0.
