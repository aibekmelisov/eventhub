# EventHub одним образом (раздел 9): интерфейс собирается Node, сервер — Maven, запускается на JRE.

# 1. Интерфейс: npm run build кладёт файлы в backend/src/main/resources/static (vite.config.ts, build.outDir).
FROM node:24 AS frontend
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2. Сервер: JAR вместе со статикой интерфейса. Тесты здесь не идут — их гоняет CI и mvnw test.
FROM maven:3.9-eclipse-temurin-21 AS backend
WORKDIR /app/backend
COPY backend/pom.xml ./
# Зависимости отдельным слоем: при правке кода они не скачиваются заново.
RUN mvn -B -q dependency:go-offline
COPY backend/src ./src
COPY --from=frontend /app/backend/src/main/resources/static ./src/main/resources/static
RUN mvn -B -q -DskipTests package

# 3. Запуск: только JRE и JAR, не от root.
FROM eclipse-temurin:21-jre
RUN useradd --system --no-create-home eventhub
WORKDIR /app
COPY --from=backend /app/backend/target/eventhub-*.jar app.jar
USER eventhub
# База — отдельный PostgreSQL. Адрес, пользователь, пароль и секреты приходят только из переменных окружения:
# SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME, SPRING_DATASOURCE_PASSWORD, APP_JWT_SECRET, APP_ADMIN_PASSWORD.
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
