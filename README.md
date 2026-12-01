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

Сервер стартует на `http://localhost:8080`. При первом запуске в папке `backend` создаётся файл базы `eventhub.db`.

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

## Как запустить тесты

```bash
cd backend
./mvnw verify                 # Windows: mvnw.cmd verify
```

Команда компилирует код, запускает тесты и собирает JAR. Тесты используют отдельный файл базы `target/eventhub_test.db` и не трогают `eventhub.db`. Отчёты лежат в `backend/target/surefire-reports`.

Те же тесты запускает GitHub Actions при каждом push и pull request (`.github/workflows/ci.yml`).

## Источник требований

EventHub — Product Requirements Specification, версия 1.0.
