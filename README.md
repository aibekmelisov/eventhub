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

## Источник требований

EventHub — Product Requirements Specification, версия 1.0.
