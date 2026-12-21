package com.eventhub.bookings;

import static com.eventhub.bookings.BookingFixtures.bookingRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import com.eventhub.auth.Role;
import com.eventhub.bookings.BookingFixtures.Hall;
import com.eventhub.bookings.BookingFixtures.TestUser;
import com.eventhub.catalog.Event;
import com.eventhub.common.PostgresTestConfig;
import com.eventhub.performances.Performance;
import com.eventhub.performances.Seat;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

// Гонки, от которых защищает SELECT … FOR UPDATE. Каждый тест разыгрывает одну и ту же сцену, без надежды на удачный момент:
// соседняя транзакция уже изменила данные, но ещё не зафиксировалась; запрос к API приходит и должен ждать;
// соседняя фиксируется — и запрос обязан увидеть её изменения, а не решать по старым данным.
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresTestConfig.class)
class RowLockTests {

	@Autowired private MockMvc mvc;
	@Autowired private ApplicationContext context;
	@Autowired private JdbcTemplate jdbc;
	@Autowired private PlatformTransactionManager transactions;

	private BookingFixtures fixtures;
	private Hall hall;
	private Event event;
	private Performance performance;
	private TestUser customer;
	private Cookie organizer;
	private Cookie admin;

	@BeforeEach
	void createShow() {
		fixtures = new BookingFixtures(context);
		hall = fixtures.createHall();
		event = fixtures.createEvent();
		performance = fixtures.createPerformance(event, hall, Instant.now().plus(30, ChronoUnit.DAYS));
		customer = fixtures.newUser(Role.CUSTOMER);
		organizer = fixtures.sessionFor(BookingFixtures.ORGANIZER);
		admin = fixtures.sessionFor(BookingFixtures.ADMIN);
	}

	@AfterEach
	void hideTestEvent() {
		fixtures.hide(event);
	}

	@Test
	void bookingWaitsAndNamesTheSeatThatWasJustTaken() throws Exception {
		MockHttpServletResponse response = whileUncommitted(() -> sell(hall.a1()),
				bookingRequest(fixtures.newCustomer(), performance, hall.a1(), hall.a2()));

		assertThat(response.getStatus()).isEqualTo(409);
		assertThat(JsonPath.<Object>read(response.getContentAsString(), "$.details.unavailableSeatIds"))
				.isEqualTo(List.of(hall.a1().getId().toString()));
		assertThat(fixtures.bookingsOf(performance)).isEqualTo(1);
	}

	@Test
	void secondCancellationKeepsTheFirstCancelledAt() throws Exception {
		String reference = JsonPath.read(mvc.perform(bookingRequest(customer.session(), performance, hall.a1()))
				.andReturn().getResponse().getContentAsString(), "$.reference");

		MockHttpServletResponse response = whileUncommitted(
				() -> jdbc.update("UPDATE bookings SET status = 'CANCELLED', cancelled_at = '2026-12-01T10:00:00Z' WHERE reference = ?", reference),
				post("/api/bookings/{reference}/cancel", reference).cookie(customer.session()));

		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(fixtures.cancelledAt(reference)).isEqualTo(Instant.parse("2026-12-01T10:00:00Z"));
	}

	@Test
	void performanceBookedMeanwhileCannotBeMovedOrDeleted() throws Exception {
		String newStart = Instant.now().plus(40, ChronoUnit.DAYS).toString();
		expectHasTickets(whileUncommitted(() -> sell(hall.a1()),
				json(patch("/api/organizer/performances/{id}", performance.getId()), organizer, "{\"startsAt\": \"" + newStart + "\"}")));

		performance = fixtures.createPerformance(event, hall, Instant.now().plus(31, ChronoUnit.DAYS));
		expectHasTickets(whileUncommitted(() -> sell(hall.a1()),
				delete("/api/organizer/performances/{id}", performance.getId()).cookie(organizer)));
	}

	@Test
	void eventBookedMeanwhileCannotBeUnpublished() throws Exception {
		expectHasTickets(whileUncommitted(() -> sell(hall.a1()),
				json(patch("/api/organizer/events/{id}", event.getId()), organizer, "{\"published\": false}")));
	}

	@Test
	void venueAndSeatBookedMeanwhileCannotBeDeleted() throws Exception {
		expectHasTickets(whileUncommitted(() -> sell(hall.a1()),
				delete("/api/admin/seats/{id}", hall.a1().getId()).cookie(admin)));

		hall = fixtures.createHall();
		performance = fixtures.createPerformance(event, hall, Instant.now().plus(31, ChronoUnit.DAYS));
		expectHasTickets(whileUncommitted(() -> sell(hall.a1()),
				delete("/api/admin/venues/{id}", hall.venue().getId()).cookie(admin)));
	}

	@Test
	void bookingOfSeatOrPerformanceDeletedMeanwhileIsRejectedWithout500() throws Exception {
		MockHttpServletResponse noSeat = whileUncommitted(
				() -> jdbc.update("DELETE FROM seats WHERE id = ?", hall.a3().getId()),
				bookingRequest(customer.session(), performance, hall.a3()));
		assertThat(noSeat.getStatus()).isEqualTo(422);

		MockHttpServletResponse noPerformance = whileUncommitted(() -> {
			jdbc.update("DELETE FROM zone_prices WHERE performance_id = ?", performance.getId());
			jdbc.update("DELETE FROM performances WHERE id = ?", performance.getId());
		}, bookingRequest(customer.session(), performance, hall.a1()));
		assertThat(noPerformance.getStatus()).isEqualTo(404);
	}

	@Test
	void simultaneousFirstPricesDoNotCollide() throws Exception {
		jdbc.update("DELETE FROM zone_prices WHERE performance_id = ?", performance.getId());

		MockHttpServletResponse response = whileUncommitted(() -> {
			lockPerformance();
			jdbc.update("INSERT INTO zone_prices (performance_id, zone_id, price_cents, created_at, updated_at) VALUES (?, ?, 1000, now(), now())",
					performance.getId(), hall.stalls().getId());
		}, json(put("/api/organizer/performances/{id}/prices", performance.getId()), organizer,
				"{\"prices\": [{\"zoneId\": \"" + hall.stalls().getId() + "\", \"priceCents\": 2000}]}"));

		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(jdbc.queryForObject("SELECT price_cents FROM zone_prices WHERE performance_id = ?", Integer.class,
				performance.getId())).isEqualTo(2000);
	}

	@Test
	void organizerAndAdministratorDoNotOverwriteEachOther() throws Exception {
		MockHttpServletResponse renamed = whileUncommitted(
				() -> jdbc.update("UPDATE events SET hidden_by_admin = true WHERE id = ?", event.getId()),
				json(patch("/api/organizer/events/{id}", event.getId()), organizer, "{\"title\": \"New title\"}"));
		assertThat(renamed.getStatus()).isEqualTo(200);
		assertThat(eventRow()).containsEntry("title", "New title").containsEntry("hidden_by_admin", true);

		MockHttpServletResponse shown = whileUncommitted(
				() -> jdbc.update("UPDATE events SET title = 'Newest title' WHERE id = ?", event.getId()),
				json(patch("/api/admin/events/{id}", event.getId()), admin, "{\"hiddenByAdmin\": false}"));
		assertThat(shown.getStatus()).isEqualTo(200);
		assertThat(eventRow()).containsEntry("title", "Newest title").containsEntry("hidden_by_admin", false);
	}

	// ----- помощники -----

	/** Меняет данные, не фиксируя; отправляет запрос из другого потока; дожидается, что он встал в очередь; фиксирует. */
	private MockHttpServletResponse whileUncommitted(Runnable change, MockHttpServletRequestBuilder request) throws Exception {
		CompletableFuture<MockHttpServletResponse> response = new TransactionTemplate(transactions).execute(status -> {
			change.run();
			CompletableFuture<MockHttpServletResponse> sent = CompletableFuture.supplyAsync(() -> {
				try {
					return mvc.perform(request).andReturn().getResponse();
				}
				catch (Exception e) {
					throw new IllegalStateException(e);
				}
			});
			waitUntilBlocked(sent);
			return sent;
		});
		return response.get(10, TimeUnit.SECONDS);
	}

	private void waitUntilBlocked(CompletableFuture<?> request) {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(4));
		while (Instant.now().isBefore(deadline)) {
			assertThat(request).as("запрос должен ждать блокировку, а не отвечать сразу").isNotDone();
			// pg_locks, а не pg_stat_activity: та внутри одной транзакции показывает застывший снимок.
			if (jdbc.queryForObject("SELECT COUNT(*) FROM pg_locks WHERE NOT granted", Integer.class) > 0) {
				return;
			}
			try {
				Thread.sleep(20);
			}
			catch (InterruptedException e) {
				throw new IllegalStateException(e);
			}
		}
		throw new AssertionError("запрос не встал в очередь за блокировкой");
	}

	private void lockPerformance() {
		jdbc.queryForList("SELECT id FROM performances WHERE id = ? FOR UPDATE", performance.getId());
	}

	/** Продажа места, как её делает бронь: блокировка показа, затем бронь и билет. */
	private void sell(Seat seat) {
		lockPerformance();
		UUID booking = UUID.randomUUID();
		jdbc.update("""
				INSERT INTO bookings (id, reference, customer_id, performance_id, status, total_cents, created_at, updated_at)
				VALUES (?, ?, ?, ?, 'CONFIRMED', 3500, now(), now())""",
				booking, booking.toString().substring(0, 8), customer.id(), performance.getId());
		jdbc.update("""
				INSERT INTO tickets (id, booking_id, performance_id, seat_id, price_cents, status, created_at, updated_at)
				VALUES (?, ?, ?, ?, 3500, 'ACTIVE', now(), now())""",
				UUID.randomUUID(), booking, performance.getId(), seat.getId());
		// Бронь держит места FOR SHARE (SeatRepository.findAllByIdForShare).
		jdbc.queryForList("SELECT id FROM seats WHERE id = ? FOR SHARE", seat.getId());
	}

	private Map<String, Object> eventRow() {
		return jdbc.queryForMap("SELECT title, hidden_by_admin FROM events WHERE id = ?", event.getId());
	}

	private static void expectHasTickets(MockHttpServletResponse response) throws Exception {
		assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(409);
		assertThat(response.getContentAsString()).contains("\"code\":\"HAS_TICKETS\"");
	}

	private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, Cookie session, String body) {
		return request.cookie(session).contentType(APPLICATION_JSON).content(body);
	}

}
