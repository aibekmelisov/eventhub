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

## Как запустить

Нужен JDK 21 или новее. Maven ставить не нужно: в папке `backend` есть Maven Wrapper (`mvnw`).

```bash
cd backend
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

Сервер стартует на `http://localhost:8080`. При первом запуске создаётся файл базы `data/eventhub.db` (путь считается от папки, из которой запущен сервер), а в него записываются схема из `schema.sql` и начальные данные из `data.sql`.

Проверка, что сервер работает:

```bash
curl http://localhost:8080/actuator/health
# {"groups":["liveness","readiness"],"status":"UP"}
```

Можно собрать JAR и запустить его:

```bash
cd backend
./mvnw package
java -jar target/eventhub-0.0.1-SNAPSHOT.jar
```

В IntelliJ IDEA: открыть папку `backend` как Maven-проект и запустить класс `com.eventhub.EventHubApplication`.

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

```bash
cd backend
./mvnw verify                 # Windows: mvnw.cmd verify
```

Команда компилирует код, запускает тесты и собирает JAR. Тесты используют отдельный файл базы `target/eventhub_test.db` и не трогают `data/eventhub.db`. Отчёты лежат в `backend/target/surefire-reports`.

Те же тесты запускает GitHub Actions при каждом push и pull request (`.github/workflows/ci.yml`).

## Источник требований

EventHub — Product Requirements Specification, версия 1.0.
