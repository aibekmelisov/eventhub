package com.eventhub.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;

// Тот же адрес базы, что в EventHubApplicationTests: Spring переиспользует уже поднятый контекст.
@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:target/eventhub_test.db")
class SqliteSchemaTests {

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private DataSource dataSource;

	@Autowired
	private PlatformTransactionManager transactionManager;

	@Test
	void schemaSqlCreatesAllNineTables() {
		List<String> tables = jdbc.queryForList(
				"SELECT name FROM sqlite_master WHERE type = 'table'", String.class);

		assertThat(tables).contains(
				"users", "venues", "seating_zones", "seats", "events",
				"performances", "zone_prices", "bookings", "tickets");
	}

	@Test
	void activeTicketIndexIsUniqueAndPartial() {
		String sql = jdbc.queryForObject(
				"SELECT sql FROM sqlite_master WHERE type = 'index' AND name = 'uq_active_ticket_per_seat' AND tbl_name = 'tickets'",
				String.class);

		assertThat(sql)
				.contains("CREATE UNIQUE INDEX")
				.contains("(performance_id, seat_id)")
				.contains("WHERE status = 'ACTIVE'");
	}

	@Test
	void sqliteSettingsAreAppliedToEveryConnection() throws SQLException {
		// Берём несколько соединений одновременно, чтобы пул выдал разные физические соединения.
		List<Connection> connections = new ArrayList<>();
		try {
			for (int i = 0; i < 3; i++) {
				connections.add(dataSource.getConnection());
			}
			for (Connection connection : connections) {
				assertThat(pragma(connection, "foreign_keys")).isEqualTo("1");
				assertThat(pragma(connection, "journal_mode")).isEqualTo("wal");
				assertThat(pragma(connection, "busy_timeout")).isEqualTo("5000");
			}
		}
		finally {
			for (Connection connection : connections) {
				connection.close();
			}
		}
	}

	@Test
	void applicationTransactionsLockWritesFromTheStart() throws SQLException {
		// Без транзакции приложения другое соединение может начать запись: проверка ниже не «занята всегда».
		try (Connection other = dataSource.getConnection()) {
			assertThat(canStartWriting(other)).isTrue();
		}

		// Транзакция через тот же менеджер, что у сервисов с @Transactional.
		TransactionStatus transaction = transactionManager.getTransaction(TransactionDefinition.withDefaults());
		try {
			// Транзакция пока только читает...
			jdbc.queryForObject("SELECT COUNT(*) FROM venues", Integer.class);
			// ...но в режиме IMMEDIATE уже захватила запись, поэтому другое соединение писать не может.
			// В режиме DEFERRED запись захватывалась бы только при первом изменении, и проверка бы не прошла.
			try (Connection other = dataSource.getConnection()) {
				assertThat(canStartWriting(other)).isFalse();
			}
		}
		finally {
			transactionManager.rollback(transaction);
		}
	}

	@Test
	void foreignKeysAreActuallyEnforced() {
		// Зона ссылается на зал, которого нет. С выключенными внешними ключами SQLite молча вставил бы строку.
		assertThatThrownBy(() -> jdbc.update("""
				INSERT INTO seating_zones (id, venue_id, name, created_at, updated_at)
				VALUES ('test-zone', 'no-such-venue', 'Партер', '2026-12-01T00:00:00Z', '2026-12-01T00:00:00Z')
				"""))
				.rootCause()
				.hasMessageContaining("FOREIGN KEY constraint failed");
	}

	@Test
	void failedBeginDoesNotLeaveConnectionHalfOpen() throws SQLException {
		try (Connection victim = dataSource.getConnection()) {
			try (Connection holder = dataSource.getConnection()) {
				holder.setAutoCommit(false); // BEGIN IMMEDIATE: запись захвачена
				setBusyTimeout(victim, 100);
				try {
					// База занята: BEGIN IMMEDIATE второго соединения падает.
					assertThatThrownBy(() -> victim.setAutoCommit(false)).hasMessageContaining("SQLITE_BUSY");
				}
				finally {
					setBusyTimeout(victim, 5000);
					holder.rollback();
				}
			} // holder возвращается в пул и отпускает запись

			// Соединение не «полуоткрыто»: автокоммит включён, и следующий BEGIN IMMEDIATE действительно захватывает запись.
			// Без SqliteConfig.withSafeBegin драйвер считал бы, что транзакция уже идёт, и BEGIN бы не выполнялся.
			assertThat(victim.getAutoCommit()).isTrue();
			victim.setAutoCommit(false);
			try (Connection other = dataSource.getConnection()) {
				assertThat(canStartWriting(other)).isFalse();
			}
			finally {
				victim.rollback();
				victim.setAutoCommit(true);
			}
		}
	}

	private static void setBusyTimeout(Connection connection, int millis) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			statement.execute("PRAGMA busy_timeout = " + millis);
		}
	}

	// Пробует начать запись с коротким ожиданием; соединение возвращается в пул с исходным busy_timeout.
	private static boolean canStartWriting(Connection connection) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			statement.execute("PRAGMA busy_timeout = 100");
			try {
				statement.execute("BEGIN IMMEDIATE");
				statement.execute("ROLLBACK");
				return true;
			}
			catch (SQLException e) {
				if (e.getMessage().contains("SQLITE_BUSY")) {
					return false;
				}
				throw e;
			}
			finally {
				statement.execute("PRAGMA busy_timeout = 5000");
			}
		}
	}

	private static String pragma(Connection connection, String name) throws SQLException {
		try (Statement statement = connection.createStatement();
				ResultSet result = statement.executeQuery("PRAGMA " + name)) {
			result.next();
			return result.getString(1);
		}
	}

}
