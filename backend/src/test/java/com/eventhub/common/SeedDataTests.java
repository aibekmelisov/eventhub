package com.eventhub.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

// Проверяет начальные данные из data.sql: они на месте, согласованы между собой и не дублируются при повторном запуске.
@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:target/eventhub_test.db")
class SeedDataTests {

	private static final String BISHKEK_VENUE = "b0000000-0000-4000-8000-000000000001";

	private static final String ALMATY_VENUE = "b0000000-0000-4000-8000-000000000002";

	private static final String SEED_EVENTS = """
			('e0000000-0000-4000-8000-000000000001', 'e0000000-0000-4000-8000-000000000002', 'e0000000-0000-4000-8000-000000000003')""";

	@Autowired
	private JdbcTemplate jdbc;

	@Autowired
	private DataSource dataSource;

	@ParameterizedTest
	@CsvSource({
			"admin@example.com,     Admin123!,     ADMIN",
			"organizer@example.com, Organizer123!, ORGANIZER",
			"customer@example.com,  Customer123!,  CUSTOMER"
	})
	void readmeAccountsExistWithMatchingPasswords(String email, String password, String role) {
		Map<String, Object> user = jdbc.queryForMap("SELECT role, password_hash FROM users WHERE email = ?", email);
		String hash = (String) user.get("password_hash");

		assertThat(user.get("role")).isEqualTo(role);
		assertThat(hash).startsWith("$2a$12$"); // BCrypt, cost 12
		assertThat(new BCryptPasswordEncoder().matches(password, hash)).isTrue();
	}

	@Test
	void venuesHaveZonesAndSeats() {
		assertThat(count("SELECT COUNT(*) FROM seats WHERE venue_id = ?", BISHKEK_VENUE)).isEqualTo(116);
		assertThat(count("SELECT COUNT(*) FROM seats WHERE venue_id = ?", ALMATY_VENUE)).isEqualTo(76);
		assertThat(count("SELECT COUNT(*) FROM seating_zones WHERE venue_id IN (?, ?)", BISHKEK_VENUE, ALMATY_VENUE))
				.isEqualTo(4);

		// Место A12 нужно тесту конкурентности (раздел 10).
		assertThat(jdbc.queryForObject("""
				SELECT z.name FROM seats s JOIN seating_zones z ON z.id = s.zone_id
				WHERE s.venue_id = ? AND s.row_label = 'A' AND s.seat_number = 12""", String.class, BISHKEK_VENUE))
				.isEqualTo("Stalls");

		// Зона места принадлежит тому же залу, что и место.
		assertThat(count("""
				SELECT COUNT(*) FROM seats s JOIN seating_zones z ON z.id = s.zone_id
				WHERE s.venue_id <> z.venue_id""")).isZero();
	}

	@Test
	void eventsArePublishedInEveryCategory() {
		List<String> categories = jdbc.queryForList(
				"SELECT category FROM events WHERE id IN " + SEED_EVENTS + " AND is_published = 1 AND hidden_by_admin = 0",
				String.class);

		assertThat(categories).containsExactlyInAnyOrder("CONCERT", "THEATRE", "OTHER");
	}

	@Test
	void performancesAreInDecemberJanuaryAtEveningLocalTime() {
		List<Map<String, Object>> performances = jdbc.queryForList("""
				SELECT p.starts_at, v.timezone FROM performances p JOIN venues v ON v.id = p.venue_id
				WHERE p.event_id IN """ + SEED_EVENTS);

		assertThat(performances).hasSize(6).allSatisfy(row -> {
			Instant startsAt = Instant.parse((String) row.get("starts_at"));
			assertThat(startsAt).isBetween(Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2027-01-31T23:59:59Z"));
			// Время в базе в UTC; по местному времени зала показ вечером. Ловит ошибку «записали местное время как UTC».
			assertThat(startsAt.atZone(ZoneId.of((String) row.get("timezone"))).getHour()).isBetween(18, 19);
		});
	}

	@Test
	void everyPerformanceHasPricesForAllZonesOfItsVenue() {
		// Зона зала без цены на показ — нарушение условия публикации (раздел 6).
		assertThat(count("""
				SELECT COUNT(*) FROM performances p
				JOIN seating_zones z ON z.venue_id = p.venue_id
				LEFT JOIN zone_prices zp ON zp.performance_id = p.id AND zp.zone_id = z.id
				WHERE p.event_id IN """ + SEED_EVENTS + " AND zp.performance_id IS NULL")).isZero();

		// Цена не ссылается на зону другого зала.
		assertThat(count("""
				SELECT COUNT(*) FROM zone_prices zp
				JOIN performances p ON p.id = zp.performance_id
				JOIN seating_zones z ON z.id = zp.zone_id
				WHERE z.venue_id <> p.venue_id""")).isZero();
	}

	@Test
	void runningDataSqlAgainChangesNothing() {
		Map<String, Integer> before = rowCounts();

		new ResourceDatabasePopulator(new ClassPathResource("data.sql")).execute(dataSource);

		assertThat(rowCounts()).isEqualTo(before);
	}

	private Map<String, Integer> rowCounts() {
		Map<String, Integer> counts = new LinkedHashMap<>();
		for (String table : List.of("users", "venues", "seating_zones", "seats", "events", "performances", "zone_prices")) {
			counts.put(table, count("SELECT COUNT(*) FROM " + table));
		}
		return counts;
	}

	private int count(String sql, Object... args) {
		return jdbc.queryForObject(sql, Integer.class, args);
	}

}
