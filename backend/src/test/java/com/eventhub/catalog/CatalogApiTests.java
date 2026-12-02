package com.eventhub.catalog;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.eventhub.auth.UserRepository;
import com.eventhub.bookings.Booking;
import com.eventhub.bookings.BookingRepository;
import com.eventhub.bookings.Ticket;
import com.eventhub.bookings.TicketRepository;
import com.eventhub.bookings.TicketStatus;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

// Каталог (разделы 5 и 6): поиск, фильтры, видимость, страница события, города, показ и карта мест.
// Каждый тест создаёт свой маленький каталог и откатывает его (@Transactional): MockMvc выполняет запрос
// в том же потоке и видит данные теста. В названиях событий — уникальная метка, q=<метка> отсекает начальные данные.
@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:target/eventhub_test.db")
@AutoConfigureMockMvc
@Transactional
class CatalogApiTests {

	private static final UUID ORGANIZER = UUID.fromString("a0000000-0000-4000-8000-000000000002");
	private static final UUID CUSTOMER = UUID.fromString("a0000000-0000-4000-8000-000000000003");

	@Autowired private MockMvc mvc;
	@Autowired private UserRepository users;
	@Autowired private VenueRepository venues;
	@Autowired private SeatingZoneRepository zones;
	@Autowired private SeatRepository seats;
	@Autowired private EventRepository events;
	@Autowired private PerformanceRepository performances;
	@Autowired private ZonePriceRepository zonePrices;
	@Autowired private BookingRepository bookings;
	@Autowired private TicketRepository tickets;

	private final String token = "t" + UUID.randomUUID().toString().substring(0, 8);

	private final Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);

	private Venue bishkek;
	private String ghostCity;
	private Event seagull;
	private Event concert;
	private Event draft;
	private Event hidden;
	private Event pastOnly;
	private Performance seagullShow;
	private Performance hiddenShow;

	@BeforeEach
	void createCatalog() {
		bishkek = venues.save(new Venue("Зал Ала-Тоо", "Бишкек", "проспект Чуй, 1", "Asia/Bishkek"));
		Venue almaty = venues.save(new Venue("Театр Абая", "Алматы", "проспект Абая, 1", "Asia/Almaty"));
		ghostCity = "Ghosttown-" + token;
		Venue ghostVenue = venues.save(new Venue("Ghost Hall", ghostCity, "1 Nowhere Street", "Asia/Bishkek"));

		// Видны в каталоге: опубликованы, не скрыты, есть будущий показ.
		seagull = event("Чайка " + token, EventCategory.THEATRE, true, false);
		seagullShow = show(seagull, bishkek, now.plus(10, ChronoUnit.DAYS));
		show(seagull, bishkek, now.minus(1, ChronoUnit.DAYS)); // прошедший показ в выдачу не попадает
		concert = event("Winter Concert " + token, EventCategory.CONCERT, true, false);
		show(concert, almaty, now.plus(20, ChronoUnit.DAYS));

		// Не видны: черновик, скрытое администратором, только прошедшие показы. Их показы раньше видимых,
		// поэтому при ошибке в фильтре они оказались бы первыми в выдаче.
		draft = event("Draft " + token, EventCategory.OTHER, false, false);
		show(draft, bishkek, now.plus(5, ChronoUnit.DAYS));
		hidden = event("Hidden " + token, EventCategory.OTHER, true, true);
		hiddenShow = show(hidden, ghostVenue, now.plus(5, ChronoUnit.DAYS));
		pastOnly = event("Past " + token, EventCategory.OTHER, true, false);
		// Показ прошёл сегодня в 00:00 UTC. Сравнение с datetime('now') ('2026-12-02 08:00:00') сочло бы его будущим:
		// в тексте '2026-12-02T00…' буква T больше пробела. Поэтому «сейчас» передаётся параметром в формате базы.
		show(pastOnly, bishkek, now.truncatedTo(ChronoUnit.DAYS));
	}

	@Test
	void searchShowsOnlyPublishedVisibleEventsWithFutureShows() throws Exception {
		mvc.perform(get("/api/events").param("q", token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.total").value(2))
				// По ближайшему показу: «Чайка» через 10 дней, концерт через 20.
				.andExpect(jsonPath("$.items[*].id", contains(id(seagull), id(concert))))
				.andExpect(jsonPath("$.items[0].category").value("THEATRE"))
				.andExpect(jsonPath("$.items[0].performances", hasSize(1))) // без прошедшего показа
				.andExpect(jsonPath("$.items[0].performances[0].startsAt").value(seagullShow.getStartsAt().toString()))
				.andExpect(jsonPath("$.items[0].performances[0].venue.city").value("Бишкек"))
				.andExpect(jsonPath("$.items[0].performances[0].venue.timezone").value("Asia/Bishkek"));
	}

	@Test
	void searchIgnoresCaseInCyrillic() throws Exception {
		// lower() и LIKE в SQLite меняют регистр только у латиницы; casefold — у любого алфавита.
		mvc.perform(get("/api/events").param("q", "чайка " + token).param("city", "бишкек"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id", contains(id(seagull))));

		mvc.perform(get("/api/events").param("q", "ЧАЙКА " + token.toUpperCase()).param("city", "БИШКЕК"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items[*].id", contains(id(seagull))));
	}

	@Test
	void filtersByCategoryCityAndDates() throws Exception {
		mvc.perform(get("/api/events").param("q", token).param("category", "CONCERT"))
				.andExpect(jsonPath("$.items[*].id", contains(id(concert))));

		mvc.perform(get("/api/events").param("q", token).param("city", "Алматы"))
				.andExpect(jsonPath("$.items[*].id", contains(id(concert))));

		// from и to — ISO 8601 в UTC; доли секунды отбрасываются, как и в базе.
		mvc.perform(get("/api/events").param("q", token)
						.param("from", now.plus(9, ChronoUnit.DAYS).plusMillis(123).toString())
						.param("to", now.plus(11, ChronoUnit.DAYS).toString()))
				.andExpect(jsonPath("$.items[*].id", contains(id(seagull))));

		// Границы включительно: показ ровно в момент from попадает в выдачу.
		mvc.perform(get("/api/events").param("q", token).param("from", seagullShow.getStartsAt().toString()))
				.andExpect(jsonPath("$.items[*].id", contains(id(seagull), id(concert))));

		mvc.perform(get("/api/events").param("q", token).param("from", now.plus(21, ChronoUnit.DAYS).toString()))
				.andExpect(jsonPath("$.total").value(0));
	}

	@Test
	void emptyResultIs200WithEmptyItems() throws Exception {
		mvc.perform(get("/api/events").param("q", "nothing-like-this-" + UUID.randomUUID()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items").isArray())
				.andExpect(jsonPath("$.items").isEmpty())
				.andExpect(jsonPath("$.total").value(0))
				.andExpect(jsonPath("$.page").value(1))
				.andExpect(jsonPath("$.limit").value(20));
	}

	@Test
	void unpublishedHiddenAndPastEventsAreNotVisible() throws Exception {
		for (Event invisible : new Event[] {draft, hidden, pastOnly}) {
			mvc.perform(get("/api/events").param("q", invisible.getTitle()))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.items").isEmpty());
		}
		// Страница черновика и скрытого события, как и их показ, для покупателя не существует.
		mvc.perform(get("/api/events/{id}", draft.getId()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mvc.perform(get("/api/events/{id}", hidden.getId())).andExpect(status().isNotFound());
		mvc.perform(get("/api/performances/{id}", hiddenShow.getId())).andExpect(status().isNotFound());
		mvc.perform(get("/api/performances/{id}/seats", hiddenShow.getId())).andExpect(status().isNotFound());
	}

	@Test
	void pagesAndInvalidParameters() throws Exception {
		mvc.perform(get("/api/events").param("q", token).param("limit", "1").param("page", "2"))
				.andExpect(jsonPath("$.items[*].id", contains(id(concert))))
				.andExpect(jsonPath("$.total").value(2))
				.andExpect(jsonPath("$.page").value(2))
				.andExpect(jsonPath("$.limit").value(1));

		mvc.perform(get("/api/events").param("limit", "101"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.details.fields[0].field").value("limit"));
		mvc.perform(get("/api/events").param("category", "OPERA"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.details.fields[0].field").value("category"));
		mvc.perform(get("/api/events").param("from", "next friday"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.details.fields[0].field").value("from"));
	}

	@Test
	void eventPageShowsDescriptionAndOnlyFutureShows() throws Exception {
		mvc.perform(get("/api/events/{id}", seagull.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value(seagull.getTitle()))
				.andExpect(jsonPath("$.description").value("Описание: " + seagull.getTitle()))
				.andExpect(jsonPath("$.performances[*].id", contains(id(seagullShow))));

		// Опубликованное событие без будущих показов открывается, но список показов пуст.
		mvc.perform(get("/api/events/{id}", pastOnly.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.performances").isEmpty());
	}

	@Test
	void citiesListOnlyPlacesWithAvailableEvents() throws Exception {
		mvc.perform(get("/api/cities"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items", hasItems("Бишкек", "Алматы", "Bishkek", "Almaty")))
				// В этом городе только скрытое событие.
				.andExpect(jsonPath("$.items", not(hasItem(ghostCity))));
	}

	@Test
	void performancePageShowsVenueTimezoneZonesAndPrices() throws Exception {
		SeatingZone stalls = zones.save(new SeatingZone(bishkek, "Партер", 1));
		zones.save(new SeatingZone(bishkek, "Балкон", 2));
		zonePrices.save(new ZonePrice(seagullShow, stalls, 3500));

		mvc.perform(get("/api/performances/{id}", seagullShow.getId()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.startsAt").value(seagullShow.getStartsAt().toString()))
				.andExpect(jsonPath("$.event.title").value(seagull.getTitle()))
				.andExpect(jsonPath("$.venue.name").value("Зал Ала-Тоо"))
				.andExpect(jsonPath("$.venue.timezone").value("Asia/Bishkek"))
				.andExpect(jsonPath("$.zones[*].name", contains("Партер", "Балкон")))
				.andExpect(jsonPath("$.zones[0].priceCents").value(3500))
				.andExpect(jsonPath("$.zones[1].priceCents").doesNotExist()); // цена не задана
	}

	@Test
	void seatMapMarksOnlyActiveTicketsAsBooked() throws Exception {
		SeatingZone stalls = zones.save(new SeatingZone(bishkek, "Партер", 1));
		SeatingZone balcony = zones.save(new SeatingZone(bishkek, "Балкон", 2));
		Seat balconyJ1 = seats.save(new Seat(bishkek, balcony, "J", 1));
		Seat a10 = seats.save(new Seat(bishkek, stalls, "A", 10));
		Seat a2 = seats.save(new Seat(bishkek, stalls, "A", 2));
		Seat a1 = seats.save(new Seat(bishkek, stalls, "A", 1));

		sell(a1, "CAT00001", TicketStatus.ACTIVE);
		sell(a2, "CAT00002", TicketStatus.CANCELLED); // отменённый билет место не занимает

		mvc.perform(get("/api/performances/{id}/seats", seagullShow.getId()))
				.andExpect(status().isOk())
				// По зонам, затем по рядам и номерам: A1, A2, A10, потом балкон.
				.andExpect(jsonPath("$.items[*].id", contains(id(a1), id(a2), id(a10), id(balconyJ1))))
				.andExpect(jsonPath("$.items[*].status", contains("BOOKED", "AVAILABLE", "AVAILABLE", "AVAILABLE")))
				.andExpect(jsonPath("$.items[0].row").value("A"))
				.andExpect(jsonPath("$.items[0].number").value(1))
				.andExpect(jsonPath("$.items[0].zoneId").value(id(stalls)));
	}

	private Event event(String title, EventCategory category, boolean published, boolean hiddenByAdmin) {
		Event event = new Event(users.findById(ORGANIZER).orElseThrow(), title, category);
		event.setDescription("Описание: " + title);
		event.setPublished(published);
		event.setHiddenByAdmin(hiddenByAdmin);
		return events.save(event);
	}

	private Performance show(Event event, Venue venue, Instant startsAt) {
		return performances.save(new Performance(event, venue, startsAt));
	}

	private void sell(Seat seat, String reference, TicketStatus status) {
		Booking booking = bookings.save(new Booking(reference, users.findById(CUSTOMER).orElseThrow(), seagullShow, 3500));
		Ticket ticket = new Ticket(booking, seagullShow, seat, 3500);
		ticket.setStatus(status);
		tickets.save(ticket);
	}

	private static String id(Event event) {
		return event.getId().toString();
	}

	private static String id(Performance performance) {
		return performance.getId().toString();
	}

	private static String id(Seat seat) {
		return seat.getId().toString();
	}

	private static String id(SeatingZone zone) {
		return zone.getId().toString();
	}

}
