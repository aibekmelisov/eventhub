package com.eventhub.bookings;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;

import com.eventhub.auth.Role;
import com.eventhub.auth.SessionCookies;
import com.eventhub.auth.SessionTokens;
import com.eventhub.auth.User;
import com.eventhub.auth.UserRepository;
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
import com.eventhub.performances.ZonePriceRepository;
import jakarta.servlet.http.Cookie;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Данные для тестов брони. Всё коммитится: эти тесты идут без @Transactional, как настоящие запросы,
 * а тестовая база живёт между запусками. Поэтому у каждого теста свой показ, свой зал и свои покупатели,
 * а событие в конце скрывается, чтобы его показы не попадали в каталог.
 */
class BookingFixtures {

	static final UUID ORGANIZER = UUID.fromString("a0000000-0000-4000-8000-000000000002");

	static final UUID ADMIN = UUID.fromString("a0000000-0000-4000-8000-000000000001");

	static final int STALLS_PRICE = 3500;

	static final int BALCONY_PRICE = 2000;

	/** Зал теста: партер (A1–A3) и балкон (J1). */
	record Hall(Venue venue, SeatingZone stalls, SeatingZone balcony, Seat a1, Seat a2, Seat a3, Seat j1) {
	}

	private final VenueRepository venues;
	private final SeatingZoneRepository zones;
	private final SeatRepository seats;
	private final EventRepository events;
	private final PerformanceRepository performances;
	private final ZonePriceRepository zonePrices;
	private final UserRepository users;
	private final BookingRepository bookings;
	private final SessionTokens tokens;
	private final JdbcTemplate jdbc;

	/** Один хеш на всех тестовых покупателей: BCrypt с cost 12 считается ~0,25 с, а пароль здесь не нужен. */
	private final String passwordHash;

	BookingFixtures(ApplicationContext context) {
		venues = context.getBean(VenueRepository.class);
		zones = context.getBean(SeatingZoneRepository.class);
		seats = context.getBean(SeatRepository.class);
		events = context.getBean(EventRepository.class);
		performances = context.getBean(PerformanceRepository.class);
		zonePrices = context.getBean(ZonePriceRepository.class);
		users = context.getBean(UserRepository.class);
		bookings = context.getBean(BookingRepository.class);
		tokens = context.getBean(SessionTokens.class);
		jdbc = context.getBean(JdbcTemplate.class);
		passwordHash = context.getBean(PasswordEncoder.class).encode("not-used-in-booking-tests");
	}

	Hall createHall() {
		Venue venue = venues.save(new Venue("Booking Test Hall", "Testville", "1 Test Street", "Asia/Bishkek"));
		SeatingZone stalls = zones.save(new SeatingZone(venue, "Stalls", 1));
		SeatingZone balcony = zones.save(new SeatingZone(venue, "Balcony", 2));
		return new Hall(venue, stalls, balcony,
				seats.save(new Seat(venue, stalls, "A", 1)),
				seats.save(new Seat(venue, stalls, "A", 2)),
				seats.save(new Seat(venue, stalls, "A", 3)),
				seats.save(new Seat(venue, balcony, "J", 1)));
	}

	Event createEvent() {
		Event event = new Event(users.findById(ORGANIZER).orElseThrow(), "Booking test " + UUID.randomUUID(), EventCategory.OTHER);
		event.setPublished(true);
		return events.save(event);
	}

	/** Свой показ на каждый тест, с ценами всех зон зала: партер 35 €, балкон 20 €. */
	Performance createPerformance(Event event, Hall hall, Instant startsAt) {
		Performance performance = performances.save(new Performance(event, hall.venue(), startsAt));
		zonePrices.save(new ZonePrice(performance, hall.stalls(), STALLS_PRICE));
		zonePrices.save(new ZonePrice(performance, hall.balcony(), BALCONY_PRICE));
		return performance;
	}

	/** Новый покупатель и cookie его сессии — без /api/auth/login, поэтому лимит попыток входа не расходуется. */
	Cookie newCustomer() {
		User customer = users.save(new User("Booking Test Customer", "customer-" + UUID.randomUUID() + "@example.com",
				passwordHash, Role.CUSTOMER));
		return sessionFor(customer.getId());
	}

	Cookie sessionFor(UUID userId) {
		return new Cookie(SessionCookies.NAME, tokens.issue(userId));
	}

	/** Скрыть событие после тестов: его будущие показы не должны появляться в каталоге. */
	void hide(Event event) {
		Event stored = events.findById(event.getId()).orElseThrow();
		stored.setHiddenByAdmin(true);
		events.save(stored);
	}

	/**
	 * Перенести показ во времени, например в прошлое: через API начавшийся показ не забронировать,
	 * поэтому тесты сначала бронируют, потом переносят. Через репозиторий, а не сырым SQL:
	 * время в базе — строгий текст ISO-8601, его формат держит конвертер.
	 */
	void reschedule(Performance performance, Instant startsAt) {
		Performance stored = performances.findById(performance.getId()).orElseThrow();
		stored.setStartsAt(startsAt);
		performances.save(stored);
	}

	BookingStatus bookingStatus(String reference) {
		return bookings.findByReference(reference).orElseThrow().getStatus();
	}

	Instant cancelledAt(String reference) {
		return bookings.findByReference(reference).orElseThrow().getCancelledAt();
	}

	void setCancelledAt(String reference, Instant cancelledAt) {
		Booking booking = bookings.findByReference(reference).orElseThrow();
		booking.setCancelledAt(cancelledAt);
		bookings.save(booking);
	}

	int activeTickets(Performance performance, Seat seat) {
		return jdbc.queryForObject(
				"SELECT COUNT(*) FROM tickets WHERE performance_id = ? AND seat_id = ? AND status = 'ACTIVE'",
				Integer.class, performance.getId().toString(), seat.getId().toString());
	}

	int bookingsOf(Performance performance) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM bookings WHERE performance_id = ?", Integer.class,
				performance.getId().toString());
	}

	static MockHttpServletRequestBuilder bookingRequest(Cookie customer, Performance performance, Seat... seatsToBook) {
		return bookingRequest(customer, performance.getId(),
				Arrays.stream(seatsToBook).map(Seat::getId).toArray(UUID[]::new));
	}

	static MockHttpServletRequestBuilder bookingRequest(Cookie customer, UUID performanceId, UUID... seatIds) {
		String seatList = Arrays.stream(seatIds).map(id -> "\"" + id + "\"").collect(Collectors.joining(", "));
		MockHttpServletRequestBuilder request = post("/api/bookings").contentType(APPLICATION_JSON)
				.content("""
						{"performanceId": "%s", "seatIds": [%s]}""".formatted(performanceId, seatList));
		return customer == null ? request : request.cookie(customer);
	}

}
