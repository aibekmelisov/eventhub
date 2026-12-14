# EventHub

EventHub — веб-приложение для поиска событий и бронирования мест на конкретный показ. Посетители выбирают места на карте зала и покупают билеты, организаторы публикуют события и задают цены по зонам, администраторы ведут залы и управляют видимостью событий.

## Документация

- [Технический дизайн](docs/technical-design.md) — архитектура, модель данных, API, бизнес-логика бронирования, безопасность, развёртывание, тестирование и план разработки.

## Стек

| Часть | Технологии |
| --- | --- |
| Сервер | Java 21, Spring Boot 4.1, Spring Data JPA, Spring Security |
| База данных | SQLite |
| Интерфейс | React 19, TypeScript, Vite, Tailwind CSS |
| Тесты | JUnit 5, MockMvc, Vitest, React Testing Library, Playwright |
| CI | GitHub Actions |
| Запуск | Docker, Docker Compose |

## Как запустить

### Docker — всё одной командой

Нужен Docker Desktop (на Windows — с WSL 2). Из корня проекта:

```bash
docker compose up --build
```

Открыть `http://localhost:8080` — интерфейс и API на одном адресе. Образ собирается в три этапа: Node 24 собирает интерфейс, Maven с Java 21 собирает JAR вместе с ним (без тестов), запускается JAR на Java 21 JRE.

- База лежит в именованном томе `eventhub-data` и переживает перезапуск и пересборку. Начать с чистой базы: `docker compose down -v`.
- Профиль `dev` в Docker не используется, поэтому Swagger UI закрыт.
- Секрет сессий `APP_JWT_SECRET` в `compose.yaml` имеет значение по умолчанию — только для своего компьютера. На демо-сервере задать свой: `APP_JWT_SECRET=$(openssl rand -hex 32) docker compose up -d --build`.

### Сервер без Docker

Нужен JDK 21 или новее. Maven ставить не нужно: в папке `backend` есть Maven Wrapper.

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

В Windows (PowerShell): `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"`.

Профиль `dev` нужен для секрета подписи сессий: в нём используется учебный секрет из `application-dev.properties`. Без профиля сервер ждёт переменную окружения `APP_JWT_SECRET` (случайная строка не короче 32 символов) и без неё не стартует.

Сервер стартует на `http://localhost:8080`. При первом запуске создаётся файл базы `data/eventhub.db` (путь считается от папки, из которой запущен сервер), а в него записываются схема из `schema.sql` и начальные данные из `data.sql`.

В профиле `dev` документация API открыта в Swagger UI: `http://localhost:8080/swagger-ui.html`. Без профиля `dev` она выключена и закрыта.

Проверка, что сервер работает:

```bash
curl http://localhost:8080/actuator/health
# {"groups":["liveness","readiness"],"status":"UP"}
```

В IntelliJ IDEA: открыть папку `backend` как Maven-проект и запустить класс `com.eventhub.EventHubApplication`, указав в конфигурации запуска Active profiles: `dev`.

### Интерфейс в режиме разработки

Нужен Node.js 24 LTS (Vite требует не ниже 20.19 или 22.12). Сервер должен работать на `localhost:8080`.

```bash
cd frontend
npm ci
npm run dev
```

Интерфейс открывается на `http://localhost:5173`, изменения в коде видны сразу. Запросы `/api` Vite пересылает на `http://localhost:8080`, поэтому браузер видит один адрес и cookie сессии работает без CORS. В `vite.config.ts` у прокси намеренно нет `changeOrigin`: с ним заголовок `Host` стал бы `localhost:8080`, `Origin` остался бы `localhost:5173`, и сервер отклонил бы вход с 403 (защита от CSRF, раздел 8 дизайна).

### Интерфейс из JAR

`npm run build` в папке `frontend` кладёт сборку в `backend/src/main/resources/static` (папка в `.gitignore`). После этого `./mvnw package` (Windows: `.\mvnw.cmd package`) собирает JAR, который отдаёт и API, и интерфейс:

```bash
java -jar backend/target/eventhub-0.0.1-SNAPSHOT.jar --spring.profiles.active=dev
```

Адреса интерфейса вроде `/bookings` или `/events/…` сервер отдаёт как `index.html`, а маршрут выбирает React Router. Неизвестные адреса под `/api`, `/actuator` и Swagger отвечают JSON 404.

## Учётные записи

При первом запуске `data.sql` создаёт три учебные учётные записи, по одной на каждую роль:

| Роль | Email | Пароль |
| --- | --- | --- |
| Администратор (`ADMIN`) | `admin@example.com` | `Admin123!` |
| Организатор (`ORGANIZER`) | `organizer@example.com` | `Organizer123!` |
| Покупатель (`CUSTOMER`) | `customer@example.com` | `Customer123!` |

В базе хранятся только BCrypt-хеши этих паролей. Учётные записи учебные, для реальных данных их не использовать.

Вместе с ними создаются:

- два зала: Ala-Too Concert Hall (Бишкек, 116 мест) и Almaty Arts Theatre (Алматы, 76 мест), в каждом зоны Stalls и Balcony;
- три опубликованных события организатора, по одному в категориях `CONCERT`, `THEATRE` и `OTHER`;
- шесть показов с 11 декабря 2026 по 23 января 2027 с ценами для всех зон.

## Как запустить тесты

Сервер:

```bash
cd backend
./mvnw test                   # Windows (PowerShell): .\mvnw.cmd test
./mvnw verify                 # тесты и сборка JAR; Windows: .\mvnw.cmd verify
```

Тесты используют отдельный файл базы `target/eventhub_test.db` и не трогают `data/eventhub.db`. Секрет сессий для тестов лежит в `src/test/resources/config/application.properties`, поэтому ни профиль, ни переменные окружения не нужны — ни локально, ни в CI. Отчёты лежат в `backend/target/surefire-reports`.

Интерфейс (Vitest и React Testing Library: карта мест, клавиатура, лимит 10 мест, 409 на оформлении):

```bash
cd frontend
npm test          # тесты
npm run lint      # линтер
npm run build     # проверка типов и сборка
```

Сквозные тесты (Playwright: Chromium, Firefox и WebKit) идут против запущенного приложения: регистрация и бронь двух мест, место, которое перехватил другой покупатель во время оформления (409), и занятое место на карте.

```bash
docker compose up --build        # в корне проекта; приложение на http://localhost:8080
cd frontend
npm ci
npx playwright install           # браузеры для тестов, один раз
npm run test:e2e
```

Один движок: `npx playwright test --project=chromium`. Другой адрес приложения — через переменную `E2E_BASE_URL`, например `E2E_BASE_URL=http://localhost:8081 npm run test:e2e`. Тесты регистрируют своих покупателей и отменяют свои брони, поэтому их можно гонять повторно на одной базе. Отчёт о падениях: `npx playwright show-report`.

GitHub Actions (`.github/workflows/ci.yml`) при каждом push и pull request запускает три задания: `mvnw verify` для сервера; линтер, тесты и сборку для интерфейса; E2E — собирает интерфейс и JAR, запускает JAR и прогоняет Playwright на трёх движках (при падении отчёт выгружается артефактом `playwright-report`).

## Источник требований

EventHub — Product Requirements Specification, версия 1.0.
