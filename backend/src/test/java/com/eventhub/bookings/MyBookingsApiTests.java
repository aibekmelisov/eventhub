package com.eventhub.bookings;

import static com.eventhub.bookings.BookingFixtures.BALCONY_PRICE;
import static com.eventhub.bookings.BookingFixtures.STALLS_PRICE;
import static com.eventhub.bookings.BookingFixtures.bookingRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.eventhub.auth.SessionCookies;
import com.eventhub.bookings.BookingFixtures.Hall;
import com.eventhub.catalog.Event;
import com.eventhub.common.PostgresTestConfig;
import com.eventhub.performances.Performance;
import com.eventhub.performances.Seat;
import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

// «Мои бронирования»: списки по вкладкам, просмотр и отмена (разделы 5 и 6), сценарий E спецификации.
// Без @Transactional, как и другие тесты брони: отмена должна по-настоящему зафиксироваться.
@SpringBootTest
@Import(PostgresTestConfig.class)
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MyBookingsApiTests {

	@Autowired private MockMvc mvc;
	@Autowired private ApplicationContext context;

	private BookingFixtures fixtures;
	private Hall hall;
	private Event event;

	/**
	 * Покупатель для проверки списков: новый, с уникальным email, входит один раз на класс (регистрация сразу
	 * даёт сессию). У customer@example.com могут быть брони других тестов, а вход ограничен
	 * 10 попытками за 15 минут. Брони этого покупателя создаёт только тест списков, поэтому списки сравниваются целиком.
	 */
	private Cookie listCustomer;

	@BeforeAll
	void createHallAndSignInOnce() throws Exception {
		fixtures = new BookingFixtures(context);
		hall = fixtures.createHall();
		event = fixtures.createEvent();
		MvcResult registration = mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON).content("""
						{"name": "List Test Customer", "email": "list-%s@example.com", "password": "list-test-password"}"""
						.formatted(UUID.randomUUID())))
				.andExpect(status().isCreated())
				.andReturn();
		Cookie session = registration.getResponse().getCookie(SessionCookies.NAME);
		listCustomer = new Cookie(session.getName(), session.getValue());
	}

	@AfterAll
	void hideTestEvent() {
		fixtures.hide(event);
	}

	@Test
	void scenarioE_cancelledSeatsAreFreeAndCanBeBookedAgain() throws Exception {
		Performance performance = performanceIn(10);
		Cookie anna = fixtures.newCustomer();
		String reference = book(anna, performance, hall.a1(), hall.j1());

		seatStatus(performance, hall.a1(), "BOOKED");
		mvc.perform(get("/api/bookings/{reference}", reference).cookie(anna))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CONFIRMED"))
				.andExpect(jsonPath("$.event.title").value(event.getTitle()))
				.andExpect(jsonPath("$.startsAt").value(stored(performance)))
				.andExpect(jsonPath("$.venue.timezone").value("Asia/Bishkek"))
				.andExpect(jsonPath("$.totalCents").value(STALLS_PRICE + BALCONY_PRICE))
				.andExpect(jsonPath("$.tickets[*].row", contains("A", "J")))
				.andExpect(jsonPath("$.tickets[*].number", contains(1, 1)))
				.andExpect(jsonPath("$.tickets[*].zone", contains("Stalls", "Balcony")))
				.andExpect(jsonPath("$.tickets[*].priceCents", contains(STALLS_PRICE, BALCONY_PRICE)))
				.andExpect(jsonPath("$.createdAt").isNotEmpty())
				.andExpect(jsonPath("$.cancelledAt").isEmpty());

		MvcResult cancelled = mvc.perform(post("/api/bookings/{reference}/cancel", reference).cookie(anna))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELLED"))
				.andExpect(jsonPath("$.tickets", hasSize(2)))
				.andReturn();
		// Время отмены — в формате базы (UTC, до секунды), и просмотр после отмены показывает то же самое.
		String cancelledAt = JsonPath.read(cancelled.getResponse().getContentAsString(), "$.cancelledAt");
		assertThat(cancelledAt).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z");
		mvc.perform(get("/api/bookings/{reference}", reference).cookie(anna))
				.andExpect(jsonPath("$.status").value("CANCELLED"))
				.andExpect(jsonPath("$.cancelledAt").value(cancelledAt));

		// Места освобождаются сразу, и их можно забронировать снова.
		seatStatus(performance, hall.a1(), "AVAILABLE");
		seatStatus(performance, hall.j1(), "AVAILABLE");
		mvc.perform(bookingRequest(fixtures.newCustomer(), performance, hall.a1())).andExpect(status().isCreated());
	}

	@Test
	void someoneElsesBookingIs404ForViewAndCancel() throws Exception {
		Performance performance = performanceIn(10);
		Cookie owner = fixtures.newCustomer();
		Cookie stranger = fixtures.newCustomer();
		String reference = book(owner, performance, hall.a1());

		// 404, а не 403: по ответу не понять, что бронь с таким референсом вообще есть.
		mvc.perform(get("/api/bookings/{reference}", reference).cookie(stranger))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"))
				.andExpect(jsonPath("$.message").value("Booking not found"));
		mvc.perform(post("/api/bookings/{reference}/cancel", reference).cookie(stranger))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		// Несуществующая бронь отвечает так же.
		mvc.perform(get("/api/bookings/{reference}", "ZZZZZZZZ").cookie(owner))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.message").value("Booking not found"));

		assertThat(fixtures.bookingStatus(reference)).isEqualTo(BookingStatus.CONFIRMED);
		mvc.perform(get("/api/bookings/{reference}", reference).cookie(owner)).andExpect(status().isOk());
	}

	@Test
	void repeatedCancelIs200AndKeepsCancelledAt() throws Exception {
		Performance performance = performanceIn(10);
		Cookie customer = fixtures.newCustomer();
		String reference = book(customer, performance, hall.a1());
		mvc.perform(post("/api/bookings/{reference}/cancel", reference).cookie(customer)).andExpect(status().isOk());

		// Обе отмены укладываются в одну секунду, поэтому ставим заведомо раннее время: перезапись была бы видна.
		Instant firstCancel = Instant.parse("2026-12-01T10:00:00Z");
		fixtures.setCancelledAt(reference, firstCancel);

		mvc.perform(post("/api/bookings/{reference}/cancel", reference).cookie(customer))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELLED"))
				.andExpect(jsonPath("$.cancelledAt").value("2026-12-01T10:00:00Z"));
		assertThat(fixtures.cancelledAt(reference)).isEqualTo(firstCancel);

		// Повтор после начала показа — тоже 200, а не 422: «уже отменена» проверяется раньше, чем «показ начался».
		fixtures.reschedule(performance, Instant.now().minus(1, ChronoUnit.MINUTES));
		mvc.perform(post("/api/bookings/{reference}/cancel", reference).cookie(customer))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cancelledAt").value("2026-12-01T10:00:00Z"));
	}

	@Test
	void cancellingStartedPerformanceIs422() throws Exception {
		Performance performance = performanceIn(10);
		Cookie customer = fixtures.newCustomer();
		String reference = book(customer, performance, hall.a1());
		fixtures.reschedule(performance, Instant.now().minus(1, ChronoUnit.MINUTES)); // показ начался

		mvc.perform(post("/api/bookings/{reference}/cancel", reference).cookie(customer))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("PERFORMANCE_STARTED"));

		assertThat(fixtures.bookingStatus(reference)).isEqualTo(BookingStatus.CONFIRMED);
		seatStatus(performance, hall.a1(), "BOOKED");
	}

	@Test
	void bookingsMoveFromUpcomingToPastAndToCancelled() throws Exception {
		Performance in5days = performanceIn(5);
		Performance in10days = performanceIn(10);
		Performance in15days = performanceIn(15);
		Performance in20days = performanceIn(20);
		String first = book(listCustomer, in5days, hall.a1(), hall.j1());
		String second = book(listCustomer, in10days, hall.a1());
		String fourth = book(listCustomer, in20days, hall.a1());
		String third = book(listCustomer, in15days, hall.a1());

		// upcoming — ближайшие сначала; без scope — то же самое.
		for (MockHttpServletRequestBuilder upcoming : new MockHttpServletRequestBuilder[] {
				get("/api/bookings").cookie(listCustomer), get("/api/bookings?scope=upcoming").cookie(listCustomer)}) {
			mvc.perform(upcoming)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.items[*].reference", contains(first, second, third, fourth)))
					.andExpect(jsonPath("$.total").value(4));
		}
		mvc.perform(get("/api/bookings?scope=upcoming").cookie(listCustomer))
				.andExpect(jsonPath("$.items[0].status").value("CONFIRMED"))
				.andExpect(jsonPath("$.items[0].event.title").value(event.getTitle()))
				.andExpect(jsonPath("$.items[0].startsAt").value(stored(in5days)))
				.andExpect(jsonPath("$.items[0].venue.name").value("Booking Test Hall"))
				.andExpect(jsonPath("$.items[0].venue.city").value("Testville"))
				.andExpect(jsonPath("$.items[0].venue.timezone").value("Asia/Bishkek"))
				.andExpect(jsonPath("$.items[0].ticketCount").value(2))
				.andExpect(jsonPath("$.items[0].totalCents").value(STALLS_PRICE + BALCONY_PRICE))
				.andExpect(jsonPath("$.items[0].tickets").doesNotExist()); // билеты — только в деталях
		expectTab("past");
		expectTab("cancelled");

		// Показы первых двух броней начались: они переходят в past — последние сначала.
		fixtures.reschedule(in5days, Instant.now().minus(2, ChronoUnit.DAYS));
		fixtures.reschedule(in10days, Instant.now().minus(1, ChronoUnit.DAYS));
		expectTab("upcoming", third, fourth);
		expectTab("past", second, first);

		// Две другие отменены: они переходят в cancelled — свежие по cancelled_at сначала.
		mvc.perform(post("/api/bookings/{reference}/cancel", third).cookie(listCustomer)).andExpect(status().isOk());
		mvc.perform(post("/api/bookings/{reference}/cancel", fourth).cookie(listCustomer)).andExpect(status().isOk());
		// Обе отмены в одну секунду: разводим время, чтобы порядок был однозначным.
		fixtures.setCancelledAt(third, Instant.parse("2026-12-01T10:00:00Z"));
		fixtures.setCancelledAt(fourth, Instant.parse("2026-12-01T11:00:00Z"));
		expectTab("upcoming");
		expectTab("cancelled", fourth, third);

		// Отменённая бронь на прошедший показ остаётся в cancelled и не попадает в past.
		fixtures.reschedule(in15days, Instant.now().minus(3, ChronoUnit.DAYS));
		expectTab("past", second, first);
		expectTab("cancelled", fourth, third);

		// Страницы и неизвестная вкладка.
		mvc.perform(get("/api/bookings?scope=past&limit=1&page=2").cookie(listCustomer))
				.andExpect(jsonPath("$.items[*].reference", contains(first)))
				.andExpect(jsonPath("$.total").value(2));
		mvc.perform(get("/api/bookings?scope=archive").cookie(listCustomer))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.details.fields[0].field").value("scope"));
	}

	@Test
	void onlyCustomersSeeAndCancelBookings() throws Exception {
		String reference = book(fixtures.newCustomer(), performanceIn(10), hall.a1());
		Cookie organizer = fixtures.sessionFor(BookingFixtures.ORGANIZER);

		for (MockHttpServletRequestBuilder request : new MockHttpServletRequestBuilder[] {
				get("/api/bookings"), get("/api/bookings/{reference}", reference),
				post("/api/bookings/{reference}/cancel", reference)}) {
			mvc.perform(request)
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
			mvc.perform(request.cookie(organizer))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		}
		assertThat(fixtures.bookingStatus(reference)).isEqualTo(BookingStatus.CONFIRMED);
	}

	private Performance performanceIn(int days) {
		return fixtures.createPerformance(event, hall, Instant.now().plus(days, ChronoUnit.DAYS));
	}

	private String book(Cookie customer, Performance performance, Seat... seats) throws Exception {
		MvcResult result = mvc.perform(bookingRequest(customer, performance, seats))
				.andExpect(status().isCreated())
				.andReturn();
		return JsonPath.read(result.getResponse().getContentAsString(), "$.reference");
	}

	private void seatStatus(Performance performance, Seat seat, String expected) throws Exception {
		mvc.perform(get("/api/performances/{id}/seats", performance.getId()))
				.andExpect(jsonPath("$.items[?(@.id == '%s')].status", seat.getId()).value(contains(expected)));
	}

	private void expectTab(String scope, String... references) throws Exception {
		mvc.perform(get("/api/bookings").param("scope", scope).cookie(listCustomer))
				.andExpect(status().isOk())
				.andExpect(references.length == 0
						? jsonPath("$.items").isEmpty()
						: jsonPath("$.items[*].reference", contains(references)))
				.andExpect(jsonPath("$.total").value(references.length));
	}

	/** Время показа так, как оно хранится и приходит в API: UTC с точностью до секунды. */
	private static String stored(Performance performance) {
		return performance.getStartsAt().truncatedTo(ChronoUnit.SECONDS).toString();
	}

}
