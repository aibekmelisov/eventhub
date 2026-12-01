package com.eventhub.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.eventhub.auth.Role;
import com.eventhub.auth.User;
import com.eventhub.auth.UserRepository;
import com.eventhub.bookings.Booking;
import com.eventhub.bookings.BookingRepository;
import com.eventhub.bookings.BookingStatus;
import com.eventhub.bookings.Ticket;
import com.eventhub.bookings.TicketRepository;
import com.eventhub.bookings.TicketStatus;
import com.eventhub.catalog.Event;
import com.eventhub.catalog.EventCategory;
import com.eventhub.catalog.EventRepository;
import com.eventhub.performances.Performance;
import com.eventhub.performances.PerformanceRepository;
import com.eventhub.performances.Seat;
import com.eventhub.performances.SeatRepository;
import com.eventhub.performances.SeatingZone;
import com.eventhub.performances.SeatingZoneRepository;
import com.eventhub.performances.Venue;
import com.eventhub.performances.VenueRepository;
import com.eventhub.performances.ZonePrice;
import com.eventhub.performances.ZonePriceId;
import com.eventhub.performances.ZonePriceRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

// Сущности JPA всех 9 таблиц и форматы хранения из раздела 4 («Форматы»).
// @Transactional: каждый тест откатывается, в тестовой базе остаются только начальные данные.
@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:target/eventhub_test.db")
@Transactional
class JpaMappingTests {

	// id из data.sql
	private static final UUID ORGANIZER = UUID.fromString("a0000000-0000-4000-8000-000000000002");
	private static final UUID BISHKEK_VENUE = UUID.fromString("b0000000-0000-4000-8000-000000000001");
	private static final UUID BISHKEK_STALLS = UUID.fromString("c1000000-0000-4000-8000-000000000001");
	private static final UUID SEAT_A12 = UUID.fromString("d1000000-0000-4000-8000-000000000112");
	private static final UUID CONCERT = UUID.fromString("e0000000-0000-4000-8000-000000000001");
	private static final UUID CONCERT_FRIDAY = UUID.fromString("f0000000-0000-4000-8000-000000000101");
	private static final UUID STANDUP_BISHKEK = UUID.fromString("f0000000-0000-4000-8000-000000000301");

	// Шаблоны SQLite GLOB: UUID в нижнем регистре и время ISO-8601 в UTC без дробных секунд.
	private static final String HEX = "[0-9a-f]";
	private static final String UUID_GLOB = HEX.repeat(8) + "-" + HEX.repeat(4) + "-" + HEX.repeat(4) + "-"
			+ HEX.repeat(4) + "-" + HEX.repeat(12);
	private static final String D = "[0-9]";
	private static final String TIME_GLOB = D.repeat(4) + "-" + D.repeat(2) + "-" + D.repeat(2) + "T"
			+ D.repeat(2) + ":" + D.repeat(2) + ":" + D.repeat(2) + "Z";

	// Колонки с UUID в каждой из 9 таблиц.
	private static final Map<String, List<String>> UUID_COLUMNS = Map.of(
			"users", List.of("id"),
			"venues", List.of("id"),
			"seating_zones", List.of("id", "venue_id"),
			"seats", List.of("id", "venue_id", "zone_id"),
			"events", List.of("id", "organizer_id"),
			"performances", List.of("id", "event_id", "venue_id"),
			"zone_prices", List.of("performance_id", "zone_id"),
			"bookings", List.of("id", "customer_id", "performance_id"),
			"tickets", List.of("id", "booking_id", "performance_id", "seat_id"));

	// Деньги, номера и логические поля — INTEGER.
	private static final Map<String, List<String>> INTEGER_COLUMNS = Map.of(
			"seating_zones", List.of("sort_order"),
			"seats", List.of("seat_number"),
			"events", List.of("is_published", "hidden_by_admin"),
			"zone_prices", List.of("price_cents"),
			"bookings", List.of("total_cents"),
			"tickets", List.of("price_cents"));

	@Autowired private UserRepository users;
	@Autowired private VenueRepository venues;
	@Autowired private SeatingZoneRepository zones;
	@Autowired private SeatRepository seats;
	@Autowired private EventRepository events;
	@Autowired private PerformanceRepository performances;
	@Autowired private ZonePriceRepository zonePrices;
	@Autowired private BookingRepository bookings;
	@Autowired private TicketRepository tickets;

	@Autowired
	private JdbcTemplate jdbc;

	@PersistenceContext
	private EntityManager entityManager;

	@Test
	void seedDataIsReadableThroughRepositories() {
		User organizer = users.findById(ORGANIZER).orElseThrow();
		assertThat(organizer.getEmail()).isEqualTo("organizer@example.com");
		assertThat(organizer.getRole()).isEqualTo(Role.ORGANIZER);
		assertThat(organizer.getCreatedAt()).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));

		Venue venue = venues.findById(BISHKEK_VENUE).orElseThrow();
		assertThat(venue.getCity()).isEqualTo("Bishkek");
		assertThat(venue.getTimezone()).isEqualTo("Asia/Bishkek");

		SeatingZone stalls = zones.findById(BISHKEK_STALLS).orElseThrow();
		assertThat(stalls.getName()).isEqualTo("Stalls");
		assertThat(stalls.getSortOrder()).isEqualTo(1);
		assertThat(stalls.getVenue().getId()).isEqualTo(BISHKEK_VENUE);

		Seat seat = seats.findById(SEAT_A12).orElseThrow();
		assertThat(seat.getRowLabel()).isEqualTo("A");
		assertThat(seat.getSeatNumber()).isEqualTo(12);
		assertThat(seat.getZone().getName()).isEqualTo("Stalls");

		Event concert = events.findById(CONCERT).orElseThrow();
		assertThat(concert.getTitle()).isEqualTo("Winter Symphony Night");
		assertThat(concert.getCategory()).isEqualTo(EventCategory.CONCERT);
		assertThat(concert.isPublished()).isTrue();
		assertThat(concert.isHiddenByAdmin()).isFalse();
		assertThat(concert.getOrganizer().getEmail()).isEqualTo("organizer@example.com");

		Performance show = performances.findById(STANDUP_BISHKEK).orElseThrow();
		assertThat(show.getStartsAt()).isEqualTo(Instant.parse("2026-12-30T12:00:00Z"));
		// 12:00 UTC — это 18:00 в зале Asia/Bishkek (ручная проверка из раздела 10).
		assertThat(show.getStartsAt().atZone(ZoneId.of(show.getVenue().getTimezone())).toLocalTime())
				.isEqualTo(LocalTime.of(18, 0));

		ZonePrice price = zonePrices.findById(new ZonePriceId(CONCERT_FRIDAY, BISHKEK_STALLS)).orElseThrow();
		assertThat(price.getPriceCents()).isEqualTo(3500);
		assertThat(price.getPerformance().getEvent().getId()).isEqualTo(CONCERT);

		// Броней и билетов в начальных данных нет; их запись и чтение проверяет следующий тест.
		// Запрос к пустым таблицам всё равно проверяет, что все колонки сущностей есть в schema.sql.
		assertThatCode(() -> {
			bookings.findAll();
			tickets.findAll();
		}).doesNotThrowAnyException();
	}

	@Test
	void newRowsAreStoredInDesignFormats() {
		// По одной новой строке в каждую из 9 таблиц.
		User organizer = users.findById(ORGANIZER).orElseThrow();
		User customer = users.save(new User("Format Check", "format-check@example.com", "$2a$12$not-a-real-hash", Role.CUSTOMER));
		Venue venue = venues.save(new Venue("Format Hall", "Bishkek", "1 Test Street", "Asia/Bishkek"));
		SeatingZone zone = zones.save(new SeatingZone(venue, "Stalls", 1));
		Seat seat = seats.save(new Seat(venue, zone, "A", 1));
		Event event = new Event(organizer, "Format Check", EventCategory.OTHER);
		event.setPublished(true);
		event = events.save(event);
		// Дробные секунды отбрасываются: в базе всегда вид 2026-12-20T13:00:00Z.
		Performance performance = performances.save(
				new Performance(event, venue, Instant.parse("2026-12-20T13:00:00.123456789Z")));
		zonePrices.save(new ZonePrice(performance, zone, 1500));
		Booking booking = new Booking("7KQ3M9XD", customer, performance, 1500);
		booking.setStatus(BookingStatus.CANCELLED);
		booking.setCancelledAt(Instant.parse("2026-12-02T10:15:30Z"));
		booking = bookings.save(booking);
		Ticket ticket = new Ticket(booking, performance, seat, 1500);
		ticket.setStatus(TicketStatus.CANCELLED);
		ticket = tickets.save(ticket);

		entityManager.flush(); // записать в базу
		entityManager.clear(); // и забыть объекты, чтобы дальше читать именно из базы

		// Новые строки находятся по UUID-строке: значит, id записан текстом, а не BLOB.
		assertThat(jdbc.queryForObject("SELECT starts_at FROM performances WHERE id = ?", String.class,
				performance.getId().toString())).isEqualTo("2026-12-20T13:00:00Z");
		assertThat(jdbc.queryForObject("SELECT cancelled_at FROM bookings WHERE id = ?", String.class,
				booking.getId().toString())).isEqualTo("2026-12-02T10:15:30Z");

		// Форматы во всех строках всех 9 таблиц: и в начальных данных, и в только что записанных через JPA.
		SoftAssertions softly = new SoftAssertions();
		UUID_COLUMNS.forEach((table, columns) -> {
			for (String column : columns) {
				softly.assertThat(badValues(table, column, "text", UUID_GLOB))
						.as("UUID текстом: %s.%s", table, column).isZero();
			}
			for (String column : List.of("created_at", "updated_at")) {
				softly.assertThat(badValues(table, column, "text", TIME_GLOB))
						.as("время текстом ISO-8601: %s.%s", table, column).isZero();
			}
		});
		softly.assertThat(badValues("performances", "starts_at", "text", TIME_GLOB))
				.as("время текстом ISO-8601: performances.starts_at").isZero();
		softly.assertThat(badValues("bookings", "cancelled_at", "text", TIME_GLOB))
				.as("время текстом ISO-8601: bookings.cancelled_at").isZero();
		INTEGER_COLUMNS.forEach((table, columns) -> {
			for (String column : columns) {
				softly.assertThat(badValues(table, column, "integer", null))
						.as("INTEGER: %s.%s", table, column).isZero();
			}
		});
		softly.assertThat(jdbc.queryForObject(
				"SELECT COUNT(*) FROM events WHERE is_published NOT IN (0, 1) OR hidden_by_admin NOT IN (0, 1)", Integer.class))
				.as("логические поля только 0 или 1").isZero();
		softly.assertAll();

		// Записанное читается обратно через репозитории.
		Ticket loadedTicket = tickets.findById(ticket.getId()).orElseThrow();
		assertThat(loadedTicket.getStatus()).isEqualTo(TicketStatus.CANCELLED);
		assertThat(loadedTicket.getPriceCents()).isEqualTo(1500);
		assertThat(loadedTicket.getSeat().getZone().getVenue().getName()).isEqualTo("Format Hall");

		Booking loadedBooking = bookings.findById(booking.getId()).orElseThrow();
		assertThat(loadedBooking.getReference()).isEqualTo("7KQ3M9XD");
		assertThat(loadedBooking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
		assertThat(loadedBooking.getCancelledAt()).isEqualTo(Instant.parse("2026-12-02T10:15:30Z"));
		assertThat(loadedBooking.getCustomer().getEmail()).isEqualTo("format-check@example.com");

		assertThat(performances.findById(performance.getId()).orElseThrow().getStartsAt())
				.isEqualTo(Instant.parse("2026-12-20T13:00:00Z"));
		assertThat(zonePrices.findById(new ZonePriceId(performance.getId(), zone.getId())).orElseThrow().getPriceCents())
				.isEqualTo(1500);
		assertThat(events.findById(event.getId()).orElseThrow().isPublished()).isTrue();
	}

	// Сколько непустых значений колонки хранится не тем типом SQLite или не в том формате.
	private int badValues(String table, String column, String type, String glob) {
		String sql = "SELECT COUNT(*) FROM " + table + " WHERE " + column + " IS NOT NULL AND (typeof(" + column + ") <> ?"
				+ (glob == null ? ")" : " OR " + column + " NOT GLOB ?)");
		Object[] args = glob == null ? new Object[] {type} : new Object[] {type, glob};
		return jdbc.queryForObject(sql, Integer.class, args);
	}

}
