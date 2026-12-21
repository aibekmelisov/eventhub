package com.eventhub.admin;

import static com.eventhub.bookings.BookingFixtures.bookingRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.eventhub.auth.Role;
import com.eventhub.bookings.BookingFixtures;
import com.eventhub.bookings.BookingFixtures.Hall;
import com.eventhub.bookings.BookingFixtures.TestUser;
import com.eventhub.catalog.Event;
import com.eventhub.common.PostgresTestConfig;
import com.eventhub.performances.Performance;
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

// Кабинет администратора (разделы 5 и 8): залы, зоны и места, видимость событий, роли.
// Без @Transactional, как и тесты брони: правила «есть билеты» проверяются на настоящих бронях.
@SpringBootTest
@Import(PostgresTestConfig.class)
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class AdminApiTests {

	@Autowired private MockMvc mvc;
	@Autowired private ApplicationContext context;
	@Autowired private JdbcTemplate jdbc;

	private BookingFixtures fixtures;
	private Cookie admin;
	private final List<Event> eventsToHide = new ArrayList<>();

	@BeforeAll
	void signInAdmin() {
		fixtures = new BookingFixtures(context);
		admin = fixtures.sessionFor(BookingFixtures.ADMIN);
	}

	@AfterAll
	void hideTestEvents() {
		eventsToHide.forEach(fixtures::hide);
	}

	@Test
	void organizersAndCustomersCannotUseAdminApi() throws Exception {
		List<MockHttpServletRequestBuilder> requests = List.of(
				get("/api/admin/venues"), get("/api/admin/events"), get("/api/admin/users"),
				post("/api/admin/venues").contentType(APPLICATION_JSON).content(venueJson("Asia/Bishkek")),
				patch("/api/admin/users/{id}/role", BookingFixtures.ORGANIZER).contentType(APPLICATION_JSON)
						.content("{\"role\": \"CUSTOMER\"}"));
		for (Role notAdmin : List.of(Role.ORGANIZER, Role.CUSTOMER)) {
			Cookie session = fixtures.newUser(notAdmin).session();
			for (MockHttpServletRequestBuilder request : requests) {
				mvc.perform(request.cookie(session))
						.andExpect(status().isForbidden())
						.andExpect(jsonPath("$.code").value("FORBIDDEN"));
			}
		}
		mvc.perform(get("/api/admin/venues")).andExpect(status().isUnauthorized());
	}

	@Test
	void eventHiddenByAdminDisappearsFromCatalog() throws Exception {
		Hall hall = fixtures.createHall();
		Event event = fixtures.createEvent();
		eventsToHide.add(event);
		Performance performance = fixtures.createPerformance(event, hall, Instant.now().plus(10, ChronoUnit.DAYS));
		mvc.perform(get("/api/events").param("q", event.getTitle()))
				.andExpect(jsonPath("$.items[*].id", contains(event.getId().toString())));

		mvc.perform(setHidden(event, true))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.hiddenByAdmin").value(true))
				.andExpect(jsonPath("$.published").value(true));

		// Скрытое событие пропадает из поиска, его страница и показ — 404, бронь — 422.
		mvc.perform(get("/api/events").param("q", event.getTitle())).andExpect(jsonPath("$.items").isEmpty());
		mvc.perform(get("/api/events/{id}", event.getId())).andExpect(status().isNotFound());
		mvc.perform(get("/api/performances/{id}", performance.getId())).andExpect(status().isNotFound());
		mvc.perform(bookingRequest(fixtures.newCustomer(), performance, hall.a1()))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.code").value("EVENT_NOT_BOOKABLE"));
		// В кабинете администратора оно видно — с отметкой.
		mvc.perform(get("/api/admin/events").param("limit", "100").cookie(admin))
				.andExpect(jsonPath("$.items[?(@.id == '%s')].hiddenByAdmin", event.getId()).value(contains(true)));

		mvc.perform(setHidden(event, false)).andExpect(jsonPath("$.hiddenByAdmin").value(false));
		mvc.perform(get("/api/events").param("q", event.getTitle()))
				.andExpect(jsonPath("$.items[*].id", contains(event.getId().toString())));
	}

	@Test
	void roleChangeTakesEffectWithoutSigningInAgain() throws Exception {
		TestUser user = fixtures.newUser(Role.CUSTOMER);
		Cookie sameSession = user.session(); // одна и та же cookie на весь тест — без повторного входа
		mvc.perform(get("/api/organizer/events").cookie(sameSession)).andExpect(status().isForbidden());

		mvc.perform(changeRole(user.id(), "ORGANIZER"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.role").value("ORGANIZER"));

		mvc.perform(get("/api/me").cookie(sameSession)).andExpect(jsonPath("$.role").value("ORGANIZER"));
		mvc.perform(get("/api/organizer/events").cookie(sameSession)).andExpect(status().isOk());
		mvc.perform(get("/api/bookings").cookie(sameSession)).andExpect(status().isForbidden()); // роль одна
		mvc.perform(get("/api/admin/users").param("role", "ORGANIZER").param("limit", "100").cookie(admin))
				.andExpect(jsonPath("$.items[?(@.id == '%s')].role", user.id()).value(contains("ORGANIZER")));

		mvc.perform(changeRole(user.id(), "CUSTOMER")).andExpect(status().isOk());
		mvc.perform(get("/api/organizer/events").cookie(sameSession)).andExpect(status().isForbidden());
		mvc.perform(get("/api/bookings").cookie(sameSession)).andExpect(status().isOk());
	}

	@Test
	void administratorRoleCannotBeChangedOrGranted() throws Exception {
		TestUser otherAdmin = fixtures.newUser(Role.ADMIN);
		TestUser customer = fixtures.newUser(Role.CUSTOMER);

		for (MockHttpServletRequestBuilder request : List.of(
				changeRole(BookingFixtures.ADMIN, "ORGANIZER"),  // своя роль
				changeRole(otherAdmin.id(), "CUSTOMER"),         // роль другого администратора
				changeRole(customer.id(), "ADMIN"))) {            // выдать роль администратора
			mvc.perform(request)
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		}
		mvc.perform(get("/api/me").cookie(admin)).andExpect(jsonPath("$.role").value("ADMIN"));
		mvc.perform(get("/api/me").cookie(otherAdmin.session())).andExpect(jsonPath("$.role").value("ADMIN"));
		mvc.perform(get("/api/me").cookie(customer.session())).andExpect(jsonPath("$.role").value("CUSTOMER"));
		mvc.perform(changeRole(UUID.randomUUID(), "ORGANIZER")).andExpect(status().isNotFound());
	}

	@Test
	void venueZonesAndSeatsAreCreatedAndValidated() throws Exception {
		mvc.perform(post("/api/admin/venues").cookie(admin).contentType(APPLICATION_JSON).content(venueJson("Mars/Olympus")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.details.fields[0].field").value("timezone"));

		String venueId = id(mvc.perform(post("/api/admin/venues").cookie(admin).contentType(APPLICATION_JSON)
						.content(venueJson("Asia/Almaty")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.timezone").value("Asia/Almaty"))
				.andExpect(jsonPath("$.zones").isEmpty())
				.andReturn());
		mvc.perform(patchVenue(venueId, "{\"timezone\": \"UTC+6\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.details.fields[0].field").value("timezone"));

		String zoneId = JsonPath.read(mvc.perform(post("/api/admin/venues/{id}/zones", venueId).cookie(admin)
						.contentType(APPLICATION_JSON).content("{\"name\": \"Stalls\", \"sortOrder\": 1}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString(), "$.zones[0].id");

		mvc.perform(addSeats(zoneId, seat("B", 1), seat("A", 2), seat("A", 1)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.zones[0].seats[*].row", contains("A", "A", "B")))
				.andExpect(jsonPath("$.zones[0].seats[*].number", contains(1, 2, 1)));

		// Дубль ряда и номера — 400, а не 500 от уникального индекса; ничего не вставляется.
		mvc.perform(addSeats(zoneId, seat("C", 1), seat("C", 1)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.details.fields[0].field").value("seats[1]"));
		mvc.perform(addSeats(zoneId, seat("C", 1), seat("A", 1)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.details.fields[0].field").value("seats[1]"))
				.andExpect(jsonPath("$.details.fields[0].message", containsString("already exists")));
		assertThat(count("SELECT COUNT(*) FROM seats WHERE venue_id = ?::uuid", venueId)).isEqualTo(3);

		mvc.perform(patchVenue(venueId, "{\"name\": \"Renamed Hall\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("Renamed Hall"));
		mvc.perform(delete("/api/admin/venues/{id}", venueId).cookie(admin)).andExpect(status().isNoContent());
	}

	@Test
	void venueAndSeatWithAnyTicketCannotBeDeleted() throws Exception {
		Hall hall = fixtures.createHall();
		Event event = fixtures.createEvent();
		eventsToHide.add(event);
		Performance performance = fixtures.createPerformance(event, hall, Instant.now().plus(10, ChronoUnit.DAYS));
		Cookie customer = fixtures.newCustomer();
		String reference = JsonPath.read(mvc.perform(bookingRequest(customer, performance, hall.a1()))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.reference");

		expectHasTickets(hall);
		// Любой билет, в том числе отменённый (раздел 12, вопрос 1): после отмены правила те же.
		mvc.perform(post("/api/bookings/{reference}/cancel", reference).cookie(customer)).andExpect(status().isOk());
		expectHasTickets(hall);

		// Место без билетов в том же зале удалить можно.
		mvc.perform(delete("/api/admin/seats/{id}", hall.a2().getId()).cookie(admin)).andExpect(status().isNoContent());
		mvc.perform(patchVenue(hall.venue().getId().toString(), "{}"))
				.andExpect(jsonPath("$.hasTickets").value(true))
				.andExpect(jsonPath("$.zones[0].seats[*].row", contains("A", "A")))
				.andExpect(jsonPath("$.zones[0].seats[*].number", contains(1, 3)))
				.andExpect(jsonPath("$.zones[0].seats[*].hasTickets", contains(true, false)));
	}

	@Test
	void venueWithoutTicketsIsDeletedWithPricesPerformancesSeatsAndZones() throws Exception {
		Hall hall = fixtures.createHall();
		Event event = fixtures.createEvent();
		eventsToHide.add(event);
		Performance performance = fixtures.createPerformance(event, hall, Instant.now().plus(10, ChronoUnit.DAYS));
		String venueId = hall.venue().getId().toString();
		String performanceId = performance.getId().toString();
		assertThat(count("SELECT COUNT(*) FROM zone_prices WHERE performance_id = ?::uuid", performanceId)).isEqualTo(2);

		mvc.perform(delete("/api/admin/venues/{id}", venueId).cookie(admin)).andExpect(status().isNoContent());

		assertThat(count("SELECT COUNT(*) FROM zone_prices WHERE performance_id = ?::uuid", performanceId)).isZero();
		assertThat(count("SELECT COUNT(*) FROM performances WHERE id = ?::uuid", performanceId)).isZero();
		assertThat(count("SELECT COUNT(*) FROM seats WHERE venue_id = ?::uuid", venueId)).isZero();
		assertThat(count("SELECT COUNT(*) FROM seating_zones WHERE venue_id = ?::uuid", venueId)).isZero();
		assertThat(count("SELECT COUNT(*) FROM venues WHERE id = ?::uuid", venueId)).isZero();
		mvc.perform(delete("/api/admin/venues/{id}", venueId).cookie(admin)).andExpect(status().isNotFound());
	}

	// ----- помощники -----

	private void expectHasTickets(Hall hall) throws Exception {
		mvc.perform(delete("/api/admin/venues/{id}", hall.venue().getId()).cookie(admin))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("HAS_TICKETS"));
		mvc.perform(delete("/api/admin/seats/{id}", hall.a1().getId()).cookie(admin))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("HAS_TICKETS"));
		assertThat(count("SELECT COUNT(*) FROM venues WHERE id = ?::uuid", hall.venue().getId().toString())).isEqualTo(1);
		assertThat(count("SELECT COUNT(*) FROM seats WHERE id = ?::uuid", hall.a1().getId().toString())).isEqualTo(1);
	}

	private MockHttpServletRequestBuilder setHidden(Event event, boolean hidden) {
		return patch("/api/admin/events/{id}", event.getId()).cookie(admin).contentType(APPLICATION_JSON)
				.content("{\"hiddenByAdmin\": " + hidden + "}");
	}

	private MockHttpServletRequestBuilder changeRole(UUID userId, String role) {
		return patch("/api/admin/users/{id}/role", userId).cookie(admin).contentType(APPLICATION_JSON)
				.content("{\"role\": \"" + role + "\"}");
	}

	private MockHttpServletRequestBuilder patchVenue(String venueId, String json) {
		return patch("/api/admin/venues/{id}", venueId).cookie(admin).contentType(APPLICATION_JSON).content(json);
	}

	private MockHttpServletRequestBuilder addSeats(String zoneId, String... seats) {
		return post("/api/admin/zones/{id}/seats", zoneId).cookie(admin).contentType(APPLICATION_JSON)
				.content("{\"seats\": [" + String.join(", ", seats) + "]}");
	}

	private static String seat(String row, int number) {
		return "{\"row\": \"" + row + "\", \"number\": " + number + "}";
	}

	private static String venueJson(String timezone) {
		return """
				{"name": "Admin Test Hall", "city": "Testville", "address": "2 Test Street", "timezone": "%s"}"""
				.formatted(timezone);
	}

	private static String id(MvcResult result) throws Exception {
		return JsonPath.read(result.getResponse().getContentAsString(), "$.id");
	}

	private int count(String sql, Object... args) {
		return jdbc.queryForObject(sql, Integer.class, args);
	}

}
