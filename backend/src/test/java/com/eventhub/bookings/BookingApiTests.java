package com.eventhub.bookings;

import static com.eventhub.bookings.BookingFixtures.BALCONY_PRICE;
import static com.eventhub.bookings.BookingFixtures.STALLS_PRICE;
import static com.eventhub.bookings.BookingFixtures.bookingRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.stream.Stream;

import javax.sql.DataSource;

import com.eventhub.bookings.BookingFixtures.Hall;
import com.eventhub.catalog.Event;
import com.eventhub.catalog.EventRepository;
import com.eventhub.common.PostgresTestConfig;
import com.eventhub.performances.Performance;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

// POST /api/bookings по шагам раздела 6 и сценариям A, B, D спецификации.
// Без @Transactional: бронь должна по-настоящему зафиксироваться, как в работающем приложении.
@SpringBootTest
@Import(PostgresTestConfig.class)
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BookingApiTests {

	@Autowired private MockMvc mvc;
	@Autowired private ApplicationContext context;
	@Autowired private EventRepository events;
	@Autowired private DataSource dataSource;

	private BookingFixtures fixtures;
	private Hall hall;
	private Event event;
	private Cookie customer;
	private Cookie otherCustomer;

	@BeforeAll
	void createHallAndCustomers() {
		fixtures = new BookingFixtures(context);
		hall = fixtures.createHall();
		event = fixtures.createEvent();
		customer = fixtures.newCustomer();
		otherCustomer = fixtures.newCustomer();
	}

	@AfterAll
	void hideTestEvents() {
		fixtures.hide(event);
	}

	@Test
	void severalSeatsInOneBookingCostTheSumOfTheirPrices() throws Exception {
		Performance performance = newPerformance();

		mvc.perform(bookingRequest(customer, performance, hall.a1(), hall.a2(), hall.j1()))
				.andExpect(status().isCreated())
				.andExpect(header().string(HttpHeaders.LOCATION, matchesPattern("/api/bookings/[0-9A-Z]{8}")))
				// 8 символов Crockford: без I, L, O, U.
				.andExpect(jsonPath("$.reference", matchesPattern("[0-9A-HJKMNP-TV-Z]{8}")))
				.andExpect(jsonPath("$.status").value("CONFIRMED"))
				.andExpect(jsonPath("$.performanceId").value(performance.getId().toString()))
				.andExpect(jsonPath("$.currency").value("EUR"))
				.andExpect(jsonPath("$.totalCents").value(STALLS_PRICE + STALLS_PRICE + BALCONY_PRICE)) // BR-4
				.andExpect(jsonPath("$.tickets[*].seatId", contains(id(hall.a1().getId()), id(hall.a2().getId()), id(hall.j1().getId()))))
				.andExpect(jsonPath("$.tickets[*].priceCents", contains(STALLS_PRICE, STALLS_PRICE, BALCONY_PRICE)))
				.andExpect(jsonPath("$.tickets[2].row").value("J"))
				.andExpect(jsonPath("$.tickets[2].number").value(1))
				.andExpect(jsonPath("$.tickets[2].zone").value("Balcony"));

		assertThat(fixtures.activeTickets(performance, hall.a1())).isEqualTo(1);
		assertThat(fixtures.activeTickets(performance, hall.j1())).isEqualTo(1);
	}

	@Test
	void sameSeatCanBeSoldForAnotherPerformance() throws Exception { // сценарий A, BR-1
		Performance friday = newPerformance();
		Performance saturday = newPerformance();

		mvc.perform(bookingRequest(customer, friday, hall.a1())).andExpect(status().isCreated());
		mvc.perform(bookingRequest(otherCustomer, saturday, hall.a1())).andExpect(status().isCreated());
	}

	@Test
	void takenSeatIs409() throws Exception { // сценарий B, BR-2
		Performance performance = newPerformance();
		mvc.perform(bookingRequest(customer, performance, hall.a1())).andExpect(status().isCreated());

		mvc.perform(bookingRequest(otherCustomer, performance, hall.a1()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SEAT_UNAVAILABLE"))
				.andExpect(jsonPath("$.details.unavailableSeatIds", contains(id(hall.a1().getId()))));

		assertThat(fixtures.activeTickets(performance, hall.a1())).isEqualTo(1);
	}

	@Test
	void oneTakenSeatOfTwoMeansNeitherIsSold() throws Exception { // сценарий D
		Performance performance = newPerformance();
		mvc.perform(bookingRequest(customer, performance, hall.a2())).andExpect(status().isCreated());

		mvc.perform(bookingRequest(otherCustomer, performance, hall.a1(), hall.a2()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SEAT_UNAVAILABLE"))
				.andExpect(jsonPath("$.details.unavailableSeatIds", contains(id(hall.a2().getId()))));

		// Свободное A1 не продано, и второй брони нет: заказ не создаётся ни частично, ни целиком.
		assertThat(fixtures.activeTickets(performance, hall.a1())).isZero();
		assertThat(fixtures.bookingsOf(performance)).isEqualTo(1);
		mvc.perform(bookingRequest(otherCustomer, performance, hall.a1())).andExpect(status().isCreated());
	}

	@Test
	void startedPerformanceIs422() throws Exception { // BR-6
		Performance started = fixtures.createPerformance(event, hall, Instant.now().minus(1, ChronoUnit.MINUTES));

		mvc.perform(bookingRequest(customer, started, hall.a1()))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("PERFORMANCE_STARTED"));
		assertThat(fixtures.bookingsOf(started)).isZero();
	}

	@Test
	void onlyCustomersCanBook() throws Exception {
		Performance performance = newPerformance();

		for (UUID notCustomer : new UUID[] {BookingFixtures.ORGANIZER, BookingFixtures.ADMIN}) {
			mvc.perform(bookingRequest(fixtures.sessionFor(notCustomer), performance, hall.a1()))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		}
		mvc.perform(bookingRequest(null, performance, hall.a1()))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		assertThat(fixtures.bookingsOf(performance)).isZero();
	}

	@Test
	void hiddenEventAndSeatsWithoutPriceAre422() throws Exception { // шаги 4 и 5
		Event hiddenEvent = fixtures.createEvent();
		Performance hiddenShow = fixtures.createPerformance(hiddenEvent, hall, Instant.now().plus(30, ChronoUnit.DAYS));
		fixtures.hide(hiddenEvent);
		mvc.perform(bookingRequest(customer, hiddenShow, hall.a1()))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("EVENT_NOT_BOOKABLE"));

		// Место из другого зала: у его зоны нет цены на этот показ.
		Hall otherHall = fixtures.createHall();
		Performance performance = newPerformance();
		mvc.perform(bookingRequest(customer, performance, hall.a1(), otherHall.a1()))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("PRICES_INCOMPLETE"))
				.andExpect(jsonPath("$.details.seatIds", contains(id(otherHall.a1().getId()))));
		assertThat(fixtures.bookingsOf(performance)).isZero();
	}

	@Test
	void invalidRequestsAre400() throws Exception { // шаг 2: от 1 до 10 уникальных мест
		Performance performance = newPerformance();
		UUID[] elevenSeats = Stream.generate(UUID::randomUUID).limit(11).toArray(UUID[]::new);

		mvc.perform(bookingRequest(customer, performance.getId()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.details.fields[0].field").value("seatIds"));
		mvc.perform(bookingRequest(customer, performance.getId(), elevenSeats))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.details.fields[0].field").value("seatIds"));
		mvc.perform(bookingRequest(customer, performance, hall.a1(), hall.a1()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.details.fields[0].message").value("must not contain duplicates"));
	}

	@Test
	void performanceLockedLongerThanLockTimeoutIs503TryAgain() throws Exception {
		Performance performance = newPerformance();

		// Другая транзакция блокирует строку показа и не отпускает дольше lock_timeout (5 с).
		try (Connection holder = dataSource.getConnection()) {
			holder.setAutoCommit(false);
			try (PreparedStatement lock = holder.prepareStatement("SELECT id FROM performances WHERE id = ? FOR UPDATE")) {
				lock.setObject(1, performance.getId());
				lock.execute();
				Instant started = Instant.now();
				mvc.perform(bookingRequest(customer, performance, hall.a1()))
						.andExpect(status().isServiceUnavailable())
						.andExpect(jsonPath("$.code").value("SERVER_BUSY"))
						.andExpect(jsonPath("$.message").value("The server is busy. Please try again."))
						.andExpect(header().string(HttpHeaders.RETRY_AFTER, "1"));
				// Бронь честно ждала lock_timeout, а не упала сразу.
				assertThat(Duration.between(started, Instant.now())).isGreaterThanOrEqualTo(Duration.ofSeconds(4));
			}
			finally {
				holder.rollback();
			}
		}
		// Блокировка снята — та же бронь проходит.
		mvc.perform(bookingRequest(customer, performance, hall.a1())).andExpect(status().isCreated());
	}

	private Performance newPerformance() {
		return fixtures.createPerformance(event, hall, Instant.now().plus(30, ChronoUnit.DAYS));
	}

	private static String id(UUID id) {
		return id.toString();
	}

}
