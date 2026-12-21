package com.eventhub.common;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * База для тестов — настоящий PostgreSQL в Docker, один контейнер на весь прогон. Адрес, порт и пароль Testcontainers
 * выдаёт сам, {@code @ServiceConnection} передаёт их приложению. Контейнер удаляется после тестов.
 * <p>
 * Без {@code @TestConfiguration} намеренно: класс подключают через {@code @Import}, а {@link ProductionStartupTests}
 * запускает приложение обычным способом, и сканирование компонентов не должно находить этот класс само.
 */
public class PostgresTestConfig {

	static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

	// destroyMethod = "": контейнер общий для всех контекстов Spring, закрытие одного не должно его останавливать.
	@Bean(destroyMethod = "")
	@ServiceConnection
	PostgreSQLContainer postgres() {
		return POSTGRES;
	}

}
