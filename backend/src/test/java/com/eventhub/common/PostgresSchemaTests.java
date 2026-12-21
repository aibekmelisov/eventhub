package com.eventhub.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

// Схема, которую создают миграции Flyway, и настройки соединений.
@SpringBootTest
@Import(PostgresTestConfig.class)
class PostgresSchemaTests {

	@Autowired
	private JdbcTemplate jdbc;

	@Test
	void migrationsCreateAllNineTables() {
		assertThat(jdbc.queryForList("SELECT tablename FROM pg_tables WHERE schemaname = 'public'", String.class))
				.contains("users", "venues", "seating_zones", "seats", "events",
						"performances", "zone_prices", "bookings", "tickets");
		assertThat(jdbc.queryForList("SELECT script FROM flyway_schema_history WHERE success ORDER BY installed_rank", String.class))
				.containsExactly("V1__schema.sql", "V2__seed.sql", "R__demo_data.sql");
	}

	@Test
	void activeTicketIndexIsUniqueAndPartial() {
		String definition = jdbc.queryForObject(
				"SELECT indexdef FROM pg_indexes WHERE tablename = 'tickets' AND indexname = 'uq_active_ticket_per_seat'",
				String.class);

		assertThat(definition)
				.startsWith("CREATE UNIQUE INDEX")
				.contains("(performance_id, seat_id)")
				.contains("WHERE (status = 'ACTIVE'::text)");
	}

	@Test
	void idsTimesAndFlagsHaveNativeTypes() {
		List<String> wrong = jdbc.queryForList("""
				SELECT table_name || '.' || column_name || ' ' || data_type FROM information_schema.columns
				WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history' AND (
				  ((column_name = 'id' OR column_name LIKE '%\\_id') AND data_type <> 'uuid')
				  OR (column_name LIKE '%\\_at' AND data_type <> 'timestamp with time zone')
				  OR (column_name IN ('is_published', 'hidden_by_admin') AND data_type <> 'boolean'))""", String.class);

		assertThat(wrong).isEmpty();
	}

	@Test
	void connectionsWaitForLocksNoLongerThanFiveSeconds() {
		assertThat(jdbc.queryForObject("SHOW lock_timeout", String.class)).isEqualTo("5s");
	}

}
