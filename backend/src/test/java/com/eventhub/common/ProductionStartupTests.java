package com.eventhub.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import com.eventhub.EventHubApplication;
import com.eventhub.auth.Role;
import com.eventhub.auth.User;
import com.eventhub.auth.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.postgresql.PostgreSQLContainer;

// Запуск с боевыми настройками: только основной application.properties, без профиля dev и без настроек тестов.
// У каждого теста своя пустая база.
class ProductionStartupTests {

	// Случайные значения, а не настоящие пароли: тест не должен ничего хранить в репозитории.
	private final String jwtSecret = UUID.randomUUID() + "-" + UUID.randomUUID();
	private final String adminPassword = UUID.randomUUID().toString();

	private String url;

	@BeforeEach
	void createEmptyDatabase() throws SQLException {
		PostgreSQLContainer postgres = PostgresTestConfig.POSTGRES;
		postgres.start(); // уже запущенный контейнер второй раз не стартует
		String database = "prod_" + UUID.randomUUID().toString().replace("-", "");
		try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
				Statement statement = connection.createStatement()) {
			statement.execute("CREATE DATABASE " + database);
		}
		url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + database);
	}

	@Test
	void doesNotStartWithoutJwtSecret() {
		assertThatThrownBy(() -> start("", adminPassword).close()).hasStackTraceContaining("APP_JWT_SECRET");
	}

	@Test
	void doesNotStartWithoutAdminPasswordWhileThereIsNoAdmin() {
		assertThatThrownBy(() -> start(jwtSecret, "").close()).hasStackTraceContaining("APP_ADMIN_PASSWORD");
		assertThatThrownBy(() -> start(jwtSecret, "short").close()).hasStackTraceContaining("APP_ADMIN_PASSWORD");
	}

	@Test
	void createsOnlyTheAdministratorAndNoDemoData() {
		try (ConfigurableApplicationContext context = start(jwtSecret, adminPassword)) {
			assertThat(context.getBean(UserRepository.class).findAll()).singleElement().satisfies(admin -> {
				assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
				assertThat(matches(context, adminPassword, admin)).isTrue();
			});
			JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
			assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM events", Integer.class)).isZero();
			assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM seats", Integer.class)).isEqualTo(116 + 76);
		}

		// Администратор уже есть: переменная больше не нужна, а новое её значение пароль не меняет.
		start(jwtSecret, "").close();
		try (ConfigurableApplicationContext context = start(jwtSecret, "another-" + UUID.randomUUID())) {
			assertThat(context.getBean(UserRepository.class).findAll()).singleElement()
					.satisfies(admin -> assertThat(matches(context, adminPassword, admin)).isTrue());
		}
	}

	private static boolean matches(ConfigurableApplicationContext context, String password, User user) {
		return context.getBean(PasswordEncoder.class).matches(password, user.getPasswordHash());
	}

	private ConfigurableApplicationContext start(String secret, String password) {
		PostgreSQLContainer postgres = PostgresTestConfig.POSTGRES;
		return new SpringApplicationBuilder(EventHubApplication.class).run(
				"--spring.config.location=classpath:/application.properties",
				"--server.port=0",
				"--spring.datasource.url=" + url,
				"--spring.datasource.username=" + postgres.getUsername(),
				"--spring.datasource.password=" + postgres.getPassword(),
				"--APP_JWT_SECRET=" + secret,
				"--APP_ADMIN_PASSWORD=" + password);
	}

}
