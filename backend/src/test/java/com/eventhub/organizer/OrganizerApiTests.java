package com.eventhub.organizer;

import static com.eventhub.bookings.BookingFixtures.bookingRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.eventhub.bookings.BookingFixtures;
import com.eventhub.bookings.BookingFixtures.Hall;
import com.eventhub.common.PostgresTestConfig;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

// Кабинет организатора (разделы 5 и 6, «Правила организатора») и сценарий F спецификации.
// Без @Transactional, как и тесты брони: правила «есть билеты» проверяются на настоящих, зафиксированных бронях.
@SpringBootTest
@Import(PostgresTestConfig.class)
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class OrganizerApiTests {

	@Autowired private MockMvc mvc;
	@Autowired private ApplicationContext context;
	@Autowired private JdbcTemplate jdbc;

	private BookingFixtures fixtures;
	private Hall hall;
	private Hall otherHall;
	private Cookie organizer;
	private Cookie otherOrganizer;

	/** События, созданные тестами; после класса скрываются, чтобы не попадать в каталог. */
	private final List<String> createdEvents = new ArrayList<>();

	@BeforeAll
	void createHallsAndOrganizers() {
		fixtures = new BookingFixtures(context);
		hall = fixtures.createHall();
		otherHall = fixtures.createHall();
		organizer = fixtures.newOrganizer();
		otherOrganizer = fixtures.newOrganizer();
	}

	@AfterAll
	void hideTestEvents() {
		createdEvents.forEach(id -> fixtures.hide(UUID.fromString(id)));
	}

	@Test
	void organizerListsAllVenuesWithTimezoneButCustomerCannot() throws Exception {
		// Учебный зал из V2__seed.sql и зал этого теста: часовой пояс нужен, чтобы ввести время показа в поясе зала.
		mvc.perform(get("/api/organizer/venues").cookie(organizer))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items[?(@.id == 'b0000000-0000-4000-8000-000000000001')].name",
						contains("Ala-Too Concert Hall")))
				.andExpect(jsonPath("$.items[?(@.id == 'b0000000-0000-4000-8000-000000000001')].timezone",
						contains("Asia/Bishkek")))
				.andExpect(jsonPath("$.items[*].id", hasItem(hall.venue().getId().toString())));

		mvc.perform(get("/api/organizer/venues").cookie(fixtures.newCustomer()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		mvc.perform(get("/api/organizer/venues"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void draftIsPublishedOnlyWithUpcomingPerformanceAndAllZonePrices() throws Exception {
		String title = "Organizer test " + UUID.randomUUID();
		String eventId = createEvent(organizer, title);

		// Нет ни одного будущего показа.
		mvc.perform(publish(organizer, eventId, true))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("PRICES_INCOMPLETE"));

		String performanceId = createPerformance(organizer, eventId, hall, daysFromNow(10));
		// Показ есть, но цены не заданы ни для одной зоны.
		mvc.perform(publish(organizer, eventId, true))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("PRICES_INCOMPLETE"))
				.andExpect(jsonPath("$.details.performanceIds", contains(performanceId)));

		// Цена только для партера — балкон без цены, публиковать всё ещё нельзя.
		mvc.perform(prices(organizer, performanceId, price(hall.stalls().getId(), 3000)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.zones[*].priceCents", contains(3000, null)));
		mvc.perform(publish(organizer, eventId, true)).andExpect(status().isUnprocessableContent());

		mvc.perform(prices(organizer, performanceId, price(hall.balcony().getId(), 1500))).andExpect(status().isOk());
		mvc.perform(publish(organizer, eventId, true))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.published").value(true))
				.andExpect(jsonPath("$.performances[0].zones[*].priceCents", contains(3000, 1500)));

		// Опубликованное событие видно в каталоге; снятое с публикации (билетов нет) — пропадает.
		mvc.perform(get("/api/events").param("q", title)).andExpect(jsonPath("$.items[*].id", contains(eventId)));
		mvc.perform(publish(organizer, eventId, false))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.published").value(false));
		mvc.perform(get("/api/events").param("q", title)).andExpect(jsonPath("$.items").isEmpty());
	}

	@Test
	void someoneElsesEventAndPerformanceAre404() throws Exception {
		String foreignEvent = createEvent(otherOrganizer, "Foreign " + UUID.randomUUID());
		String foreignPerformance = createPerformance(otherOrganizer, foreignEvent, hall, daysFromNow(10));

		List<MockHttpServletRequestBuilder> requests = List.of(
				patch("/api/organizer/events/{id}", foreignEvent).contentType(APPLICATION_JSON).content("{\"title\": \"Hacked\"}"),
				post("/api/organizer/events/{id}/performances", foreignEvent).contentType(APPLICATION_JSON)
						.content(performanceJson(hall, daysFromNow(5))),
				patch("/api/organizer/performances/{id}", foreignPerformance).contentType(APPLICATION_JSON)
						.content("{\"startsAt\": \"" + daysFromNow(12) + "\"}"),
				prices(null, foreignPerformance, price(hall.stalls().getId(), 1)),
				get("/api/organizer/performances/{id}/bookings", foreignPerformance),
				delete("/api/organizer/performances/{id}", foreignPerformance));
		// 404, а не 403: по ответу не понять, что чужое событие существует.
		for (MockHttpServletRequestBuilder request : requests) {
			mvc.perform(request.cookie(organizer))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		}

		mvc.perform(get("/api/organizer/events").cookie(organizer))
				.andExpect(jsonPath("$.items[*].id", not(hasItem(foreignEvent))));
		// У владельца ничего не изменилось.
		mvc.perform(get("/api/organizer/events").cookie(otherOrganizer))
				.andExpect(jsonPath("$.items[?(@.id == '%s')].title", foreignEvent).value(not(contains("Hacked"))))
				.andExpect(jsonPath("$.items[?(@.id == '%s')].performances[*].id", foreignEvent).value(contains(foreignPerformance)));
	}

	@Test
	void customersAndAdminsCannotUseOrganizerApi() throws Exception {
		Cookie customer = fixtures.newCustomer();
		Cookie admin = fixtures.sessionFor(BookingFixtures.ADMIN);
		for (Cookie notOrganizer : List.of(customer, admin)) {
			mvc.perform(get("/api/organizer/events").cookie(notOrganizer))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
			mvc.perform(post("/api/organizer/events").cookie(notOrganizer).contentType(APPLICATION_JSON)
							.content(eventJson("Should not exist")))
					.andExpect(status().isForbidden());
		}
		mvc.perform(get("/api/organizer/events")).andExpect(status().isUnauthorized());
	}

	@Test
	void performanceWithTicketsCannotBeDeletedMovedOrRehoused() throws Exception {
		String eventId = createEvent(organizer, "Sold " + UUID.randomUUID());
		String performanceId = publishedPerformance(eventId, daysFromNow(10));
		Cookie customer = fixtures.newCustomer();
		String reference = book(customer, performanceId, hall.a1());

		expectHasTickets(performanceId, eventId);

		// «Есть билеты» — любые, в том числе отменённые (раздел 12, вопрос 1): после отмены правила те же.
		mvc.perform(post("/api/bookings/{reference}/cancel", reference).cookie(customer)).andExpect(status().isOk());
		expectHasTickets(performanceId, eventId);

		// Изменение «на то же самое» — не изменение: его можно отправить и при билетах.
		mvc.perform(patchPerformance(performanceId, "{\"venueId\": \"" + hall.venue().getId() + "\"}"))
				.andExpect(status().isOk());
		mvc.perform(get("/api/organizer/events").cookie(organizer))
				.andExpect(jsonPath("$.items[?(@.id == '%s')].performances[0].hasTickets", eventId).value(contains(true)));
	}

	@Test
	void performanceWithoutTicketsCanBeMovedRehousedAndDeleted() throws Exception {
		String eventId = createEvent(organizer, "Draft " + UUID.randomUUID());
		String performanceId = createPerformance(organizer, eventId, hall, daysFromNow(10));
		mvc.perform(prices(organizer, performanceId, price(hall.stalls().getId(), 3000), price(hall.balcony().getId(), 1500)))
				.andExpect(status().isOk());

		Instant moved = daysFromNow(12).truncatedTo(ChronoUnit.SECONDS);
		mvc.perform(patchPerformance(performanceId, "{\"startsAt\": \"" + moved + "\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.startsAt").value(moved.toString()));

		// Новый зал: цены старого удалены — их зоны из другого зала; в новом зале цены задаются заново.
		mvc.perform(patchPerformance(performanceId, "{\"venueId\": \"" + otherHall.venue().getId() + "\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.venue.id").value(otherHall.venue().getId().toString()))
				.andExpect(jsonPath("$.zones[*].zoneId", contains(otherHall.stalls().getId().toString(), otherHall.balcony().getId().toString())))
				.andExpect(jsonPath("$.zones[*].priceCents", contains(nullValue(), nullValue())));
		assertThat(pricesInDatabase(performanceId)).isZero();

		mvc.perform(prices(organizer, performanceId, price(otherHall.stalls().getId(), 2000))).andExpect(status().isOk());
		mvc.perform(delete("/api/organizer/performances/{id}", performanceId).cookie(organizer))
				.andExpect(status().isNoContent());
		assertThat(pricesInDatabase(performanceId)).isZero();
		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM performances WHERE id = ?::uuid", Integer.class, performanceId)).isZero();
	}

	@Test
	void scenarioF_raisedZonePriceDoesNotChangeBoughtTickets() throws Exception {
		String eventId = createEvent(organizer, "Price change " + UUID.randomUUID());
		String performanceId = publishedPerformance(eventId, daysFromNow(10)); // партер 35 €
		Cookie anna = fixtures.newCustomer();
		String annasBooking = book(anna, performanceId, hall.a1());

		mvc.perform(prices(organizer, performanceId, price(hall.stalls().getId(), 4000)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.zones[0].priceCents").value(4000));

		// Купленный билет — по старой цене (BR-5); новый — по новой.
		mvc.perform(get("/api/bookings/{reference}", annasBooking).cookie(anna))
				.andExpect(jsonPath("$.tickets[0].priceCents").value(3500))
				.andExpect(jsonPath("$.totalCents").value(3500));
		String laterBooking = book(fixtures.newCustomer(), performanceId, hall.a2());

		// Ещё одна бронь отменена: она в списке, но её место не продано (BR-7).
		Cookie boris = fixtures.newCustomer();
		String cancelled = book(boris, performanceId, hall.a3());
		mvc.perform(post("/api/bookings/{reference}/cancel", cancelled).cookie(boris)).andExpect(status().isOk());

		// Брони созданы в одну секунду, поэтому порядок между ними не проверяем: ищем каждую по референсу.
		mvc.perform(get("/api/organizer/performances/{id}/bookings", performanceId).cookie(organizer))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ticketsSold").value(2))
				.andExpect(jsonPath("$.revenueCents").value(3500 + 4000))
				.andExpect(jsonPath("$.bookings[*].reference", containsInAnyOrder(annasBooking, laterBooking, cancelled)))
				.andExpect(jsonPath("$.bookings[?(@.reference == '%s')].seats[0].priceCents", annasBooking).value(contains(3500)))
				.andExpect(jsonPath("$.bookings[?(@.reference == '%s')].seats[0].priceCents", laterBooking).value(contains(4000)))
				.andExpect(jsonPath("$.bookings[?(@.reference == '%s')].status", cancelled).value(contains("CANCELLED")))
				.andExpect(jsonPath("$.bookings[?(@.reference == '%s')].seats[0].row", annasBooking).value(contains("A")))
				.andExpect(jsonPath("$.bookings[?(@.reference == '%s')].customerName", annasBooking)
						.value(contains("Booking Test Customer")));

		// После начала показа цену не изменить.
		fixtures.reschedule(UUID.fromString(performanceId), Instant.now().minus(1, ChronoUnit.MINUTES));
		mvc.perform(prices(organizer, performanceId, price(hall.stalls().getId(), 5000)))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("PERFORMANCE_STARTED"));
	}

	@Test
	void invalidInputIs400() throws Exception {
		String eventId = createEvent(organizer, "Validation " + UUID.randomUUID());
		String performanceId = createPerformance(organizer, eventId, hall, daysFromNow(10));

		expectInvalid(post("/api/organizer/events").cookie(organizer).contentType(APPLICATION_JSON).content("""
				{"title": "Bad image", "category": "CONCERT", "imageUrl": "http://example.com/a.png"}"""), "imageUrl");
		expectInvalid(post("/api/organizer/events/{id}/performances", eventId).cookie(organizer)
				.contentType(APPLICATION_JSON).content(performanceJson(hall, Instant.now().minus(1, ChronoUnit.DAYS))), "startsAt");
		expectInvalid(post("/api/organizer/events/{id}/performances", eventId).cookie(organizer)
				.contentType(APPLICATION_JSON).content("""
						{"venueId": "%s", "startsAt": "%s"}""".formatted(UUID.randomUUID(), daysFromNow(5))), "venueId");
		expectInvalid(prices(organizer, performanceId, price(hall.stalls().getId(), -1)), "prices[0].priceCents");
		expectInvalid(prices(organizer, performanceId, price(otherHall.stalls().getId(), 1000)), "prices");
		expectInvalid(prices(organizer, performanceId, price(hall.stalls().getId(), 1000), price(hall.stalls().getId(), 2000)), "prices");
	}

	// ----- помощники -----

	private void expectHasTickets(String performanceId, String eventId) throws Exception {
		List<MockHttpServletRequestBuilder> forbidden = List.of(
				delete("/api/organizer/performances/{id}", performanceId).cookie(organizer),
				patchPerformance(performanceId, "{\"startsAt\": \"" + daysFromNow(11) + "\"}"),
				patchPerformance(performanceId, "{\"venueId\": \"" + otherHall.venue().getId() + "\"}"),
				publish(organizer, eventId, false));
		for (MockHttpServletRequestBuilder request : forbidden) {
			mvc.perform(request)
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.code").value("HAS_TICKETS"));
		}
		// Показ на месте, зал и время не изменились.
		mvc.perform(get("/api/organizer/events").cookie(organizer))
				.andExpect(jsonPath("$.items[?(@.id == '%s')].published", eventId).value(contains(true)))
				.andExpect(jsonPath("$.items[?(@.id == '%s')].performances[0].venue.id", eventId)
						.value(contains(hall.venue().getId().toString())));
	}

	private String createEvent(Cookie owner, String title) throws Exception {
		MvcResult result = mvc.perform(post("/api/organizer/events").cookie(owner).contentType(APPLICATION_JSON)
						.content(eventJson(title)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.published").value(false)) // всегда черновик
				.andExpect(jsonPath("$.performances").isEmpty())
				.andReturn();
		String id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
		createdEvents.add(id);
		return id;
	}

	private String createPerformance(Cookie owner, String eventId, Hall in, Instant startsAt) throws Exception {
		MvcResult result = mvc.perform(post("/api/organizer/events/{id}/performances", eventId).cookie(owner)
						.contentType(APPLICATION_JSON).content(performanceJson(in, startsAt)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.hasTickets").value(false))
				.andReturn();
		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}

	/** Опубликованное событие с одним показом в зале теста: партер 35 €, балкон 20 €. */
	private String publishedPerformance(String eventId, Instant startsAt) throws Exception {
		String performanceId = createPerformance(organizer, eventId, hall, startsAt);
		mvc.perform(prices(organizer, performanceId, price(hall.stalls().getId(), BookingFixtures.STALLS_PRICE),
				price(hall.balcony().getId(), BookingFixtures.BALCONY_PRICE))).andExpect(status().isOk());
		mvc.perform(publish(organizer, eventId, true)).andExpect(status().isOk());
		return performanceId;
	}

	private String book(Cookie customer, String performanceId, Seat seat) throws Exception {
		MvcResult result = mvc.perform(bookingRequest(customer, UUID.fromString(performanceId), seat.getId()))
				.andExpect(status().isCreated())
				.andReturn();
		return JsonPath.read(result.getResponse().getContentAsString(), "$.reference");
	}

	private void expectInvalid(MockHttpServletRequestBuilder request, String field) throws Exception {
		mvc.perform(request)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.details.fields[0].field").value(field));
	}

	private MockHttpServletRequestBuilder publish(Cookie owner, String eventId, boolean published) {
		return patch("/api/organizer/events/{id}", eventId).cookie(owner).contentType(APPLICATION_JSON)
				.content("{\"published\": " + published + "}");
	}

	private MockHttpServletRequestBuilder patchPerformance(String performanceId, String json) {
		return patch("/api/organizer/performances/{id}", performanceId).cookie(organizer)
				.contentType(APPLICATION_JSON).content(json);
	}

	private static MockHttpServletRequestBuilder prices(Cookie owner, String performanceId, String... items) {
		MockHttpServletRequestBuilder request = put("/api/organizer/performances/{id}/prices", performanceId)
				.contentType(APPLICATION_JSON).content("{\"prices\": [" + String.join(", ", items) + "]}");
		return owner == null ? request : request.cookie(owner);
	}

	private static String price(UUID zoneId, int priceCents) {
		return "{\"zoneId\": \"" + zoneId + "\", \"priceCents\": " + priceCents + "}";
	}

	private static String eventJson(String title) {
		return """
				{"title": "%s", "category": "CONCERT", "description": "Test event", "imageUrl": "https://example.com/poster.png"}"""
				.formatted(title);
	}

	private static String performanceJson(Hall in, Instant startsAt) {
		return "{\"venueId\": \"" + in.venue().getId() + "\", \"startsAt\": \"" + startsAt + "\"}";
	}

	private int pricesInDatabase(String performanceId) {
		return jdbc.queryForObject("SELECT COUNT(*) FROM zone_prices WHERE performance_id = ?::uuid", Integer.class, performanceId);
	}

	private static Instant daysFromNow(int days) {
		return Instant.now().plus(days, ChronoUnit.DAYS);
	}

}
