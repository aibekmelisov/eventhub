package com.eventhub.organizer;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.eventhub.auth.UserRepository;
import com.eventhub.bookings.Booking;
import com.eventhub.bookings.BookingRepository;
import com.eventhub.bookings.Ticket;
import com.eventhub.bookings.TicketRepository;
import com.eventhub.bookings.TicketStatus;
import com.eventhub.catalog.Event;
import com.eventhub.catalog.EventRepository;
import com.eventhub.common.ApiException;
import com.eventhub.common.PageResponse;
import com.eventhub.performances.Performance;
import com.eventhub.performances.PerformanceRepository;
import com.eventhub.performances.Seat;
import com.eventhub.performances.SeatingZone;
import com.eventhub.performances.SeatingZoneRepository;
import com.eventhub.performances.Venue;
import com.eventhub.performances.VenueRepository;
import com.eventhub.performances.VenueSummary;
import com.eventhub.performances.ZonePrice;
import com.eventhub.performances.ZonePriceRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Кабинет организатора (разделы 5 и 6, «Правила организатора»). Организатор видит и меняет только свои события:
 * чужое событие или показ — 404, как несуществующие.
 * <p>
 * Каждое изменение — одна транзакция, и первым запросом она блокирует нужные строки (SELECT … FOR UPDATE).
 * Бронь блокирует ту же строку показа, поэтому вклиниться между проверкой «есть билеты» и изменением она не может —
 * она ждёт, пока эта транзакция зафиксируется, и уже видит новое состояние показа.
 * Порядок блокировок везде один: событие → показы (по id) → зал.
 */
@Service
@PreAuthorize("hasRole('ORGANIZER')")
public class OrganizerService {

	private final EventRepository events;
	private final PerformanceRepository performances;
	private final VenueRepository venues;
	private final SeatingZoneRepository zones;
	private final ZonePriceRepository zonePrices;
	private final TicketRepository tickets;
	private final BookingRepository bookings;
	private final UserRepository users;
	private final OrganizerViews views;
	private final Clock clock;

	public OrganizerService(EventRepository events, PerformanceRepository performances, VenueRepository venues,
			SeatingZoneRepository zones, ZonePriceRepository zonePrices, TicketRepository tickets,
			BookingRepository bookings, UserRepository users, OrganizerViews views, Clock clock) {
		this.events = events;
		this.performances = performances;
		this.venues = venues;
		this.zones = zones;
		this.zonePrices = zonePrices;
		this.tickets = tickets;
		this.bookings = bookings;
		this.users = users;
		this.views = views;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public PageResponse<OrganizerEventView> events(UUID organizerId, int page, int limit) {
		Page<Event> found = events.findByOrganizerIdOrderByCreatedAtDescIdDesc(organizerId, PageRequest.of(page - 1, limit));
		return new PageResponse<>(views.events(found.getContent()), found.getTotalElements(), page, limit);
	}

	/** Залы для формы показа: организатор выбирает зал, а время вводит в его часовом поясе (раздел 7). */
	@Transactional(readOnly = true)
	public List<VenueSummary> venues() {
		return venues.findAllByOrderByCityAscNameAscIdAsc().stream().map(VenueSummary::of).toList();
	}

	/** Новое событие — всегда черновик: опубликовать можно только после показов и цен. */
	@Transactional
	public OrganizerEventView createEvent(UUID organizerId, EventRequest body) {
		Event event = new Event(users.getReferenceById(organizerId), body.title().trim(), body.category());
		event.setDescription(emptyToNull(body.description()));
		event.setImageUrl(emptyToNull(body.imageUrl()));
		return views.event(events.save(event));
	}

	@Transactional
	public OrganizerEventView updateEvent(UUID organizerId, UUID eventId, EventPatch body) {
		Event event = ownedEvent(organizerId, eventId);
		if (body.published() != null) {
			// Брони, переносы и цены показов ждут: иначе они проскочили бы между проверками ниже и публикацией.
			performances.findByEventIdForUpdate(eventId);
		}
		if (body.title() != null) {
			event.setTitle(body.title().trim());
		}
		if (body.category() != null) {
			event.setCategory(body.category());
		}
		if (body.description() != null) {
			event.setDescription(emptyToNull(body.description()));
		}
		if (body.imageUrl() != null) {
			event.setImageUrl(emptyToNull(body.imageUrl()));
		}
		if (Boolean.TRUE.equals(body.published()) && !event.isPublished()) {
			checkCanPublish(event);
			event.setPublished(true);
		}
		if (Boolean.FALSE.equals(body.published()) && event.isPublished()) {
			// Раздел 12, вопрос 2: покупатели с билетами не должны остаться без события.
			if (tickets.existsByEventId(eventId)) {
				throw hasTickets("This event has tickets and cannot be unpublished");
			}
			event.setPublished(false);
		}
		return views.event(event);
	}

	@Transactional
	public OrganizerPerformanceView createPerformance(UUID organizerId, UUID eventId, PerformanceRequest body) {
		Event event = ownedEvent(organizerId, eventId);
		Venue venue = venue(body.venueId());
		Performance performance = performances.save(new Performance(event, venue, futureStart(body.startsAt())));
		return views.performance(performance);
	}

	/** Перенос и смена зала — только если у показа нет ни одного билета (раздел 6). */
	@Transactional
	public OrganizerPerformanceView updatePerformance(UUID organizerId, UUID performanceId, PerformancePatch body) {
		Performance performance = ownedPerformance(organizerId, performanceId);
		Venue newVenue = body.venueId() == null || body.venueId().equals(performance.getVenue().getId())
				? null : venue(body.venueId());
		Instant newStart = body.startsAt() == null ? null : body.startsAt().truncatedTo(ChronoUnit.SECONDS);
		boolean timeChanges = newStart != null && !newStart.equals(performance.getStartsAt());
		if ((newVenue != null || timeChanges) && tickets.existsByPerformanceId(performanceId)) {
			throw hasTickets("This performance has tickets: its time and venue cannot change");
		}
		if (timeChanges) {
			performance.setStartsAt(futureStart(newStart));
		}
		if (newVenue != null) {
			// Цены ссылаются на зоны старого зала: сначала удалить их (FK RESTRICT), в новом зале цены задаются заново.
			zonePrices.deleteByPerformanceId(performanceId);
			performance.setVenue(newVenue);
		}
		return views.performance(performance);
	}

	/** Удалить показ — только без билетов. Сначала его цены: внешний ключ не даст удалить показ, пока они есть. */
	@Transactional
	public void deletePerformance(UUID organizerId, UUID performanceId) {
		Performance performance = ownedPerformance(organizerId, performanceId);
		if (tickets.existsByPerformanceId(performanceId)) {
			throw hasTickets("This performance has tickets and cannot be deleted");
		}
		zonePrices.deleteByPerformanceId(performanceId);
		performances.delete(performance);
	}

	/** Цены зон до начала показа. Купленные билеты хранят свою цену и не меняются (BR-5, сценарий F). */
	@Transactional
	public OrganizerPerformanceView setPrices(UUID organizerId, UUID performanceId, PricesRequest body) {
		Performance performance = ownedPerformance(organizerId, performanceId);
		if (!performance.getStartsAt().isAfter(clock.instant())) {
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "PERFORMANCE_STARTED",
					"This performance has already started");
		}
		Map<UUID, SeatingZone> venueZones = zones.findByVenueIdOrderBySortOrderAscNameAsc(performance.getVenue().getId())
				.stream().collect(Collectors.toMap(SeatingZone::getId, Function.identity()));
		for (PricesRequest.ZonePriceItem item : body.prices()) {
			if (!venueZones.containsKey(item.zoneId())) {
				throw ApiException.invalidField("prices", "zone " + item.zoneId() + " is not in this performance's venue");
			}
		}
		Map<UUID, ZonePrice> current = zonePrices.findByPerformanceId(performanceId).stream()
				.collect(Collectors.toMap(price -> price.getId().getZoneId(), Function.identity()));
		for (PricesRequest.ZonePriceItem item : body.prices()) {
			ZonePrice existing = current.get(item.zoneId());
			if (existing != null) {
				existing.setPriceCents(item.priceCents());
			}
			else {
				zonePrices.save(new ZonePrice(performance, venueZones.get(item.zoneId()), item.priceCents()));
			}
		}
		return views.performance(performance);
	}

	@Transactional(readOnly = true)
	public PerformanceSales sales(UUID organizerId, UUID performanceId) {
		// Только чтение: блокировка не нужна, иначе отчёт задерживал бы брони.
		Performance performance = owned(performances.findById(performanceId), organizerId);
		List<Ticket> all = tickets.findByPerformanceWithSeats(performanceId);
		List<Ticket> active = all.stream().filter(ticket -> ticket.getStatus() == TicketStatus.ACTIVE).toList();
		Map<UUID, List<Ticket>> byBooking = all.stream().collect(Collectors.groupingBy(ticket -> ticket.getBooking().getId()));
		List<PerformanceSales.Sale> sales = bookings.findByPerformanceWithCustomer(performanceId).stream()
				.map(booking -> sale(booking, byBooking.getOrDefault(booking.getId(), List.of())))
				.toList();
		return new PerformanceSales(performance.getId(), performance.getStartsAt(), active.size(),
				active.stream().mapToInt(Ticket::getPriceCents).sum(), sales);
	}

	/** Раздел 6: есть хотя бы один будущий показ, и у каждого показа заданы цены всех зон его зала. */
	private void checkCanPublish(Event event) {
		List<Performance> eventPerformances = performances.findWithVenueByEventIds(List.of(event.getId()));
		Instant now = clock.instant();
		if (eventPerformances.stream().noneMatch(performance -> performance.getStartsAt().isAfter(now))) {
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "PRICES_INCOMPLETE",
					"Add at least one upcoming performance before publishing");
		}
		List<UUID> incomplete = views.performanceViews(eventPerformances).stream()
				.filter(view -> view.zones().stream().anyMatch(zone -> zone.priceCents() == null))
				.map(OrganizerPerformanceView::id)
				.toList();
		if (!incomplete.isEmpty()) {
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "PRICES_INCOMPLETE",
					"Set a price for every zone of every performance before publishing",
					Map.of("performanceIds", incomplete));
		}
	}

	private static PerformanceSales.Sale sale(Booking booking, List<Ticket> bookingTickets) {
		List<PerformanceSales.SoldSeat> seats = bookingTickets.stream()
				.sorted((a, b) -> Seat.MAP_ORDER.compare(a.getSeat(), b.getSeat()))
				.map(ticket -> new PerformanceSales.SoldSeat(ticket.getSeat().getRowLabel(), ticket.getSeat().getSeatNumber(),
						ticket.getSeat().getZone().getName(), ticket.getPriceCents()))
				.toList();
		return new PerformanceSales.Sale(booking.getReference(), booking.getStatus(), booking.getCustomer().getName(),
				booking.getTotalCents(), booking.getCreatedAt(), booking.getCancelledAt(), seats);
	}

	/** Своё событие под блокировкой строки. */
	private Event ownedEvent(UUID organizerId, UUID eventId) {
		return events.findByIdForUpdate(eventId)
				.filter(event -> event.getOrganizer().getId().equals(organizerId))
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found"));
	}

	/** Свой показ под блокировкой строки. */
	private Performance ownedPerformance(UUID organizerId, UUID performanceId) {
		return owned(performances.findByIdForUpdate(performanceId), organizerId);
	}

	private static Performance owned(Optional<Performance> found, UUID organizerId) {
		return found.filter(performance -> performance.getEvent().getOrganizer().getId().equals(organizerId))
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Performance not found"));
	}

	/** Зал для показа: до конца транзакции его нельзя удалить. */
	private Venue venue(UUID venueId) {
		return venues.findByIdForShare(venueId).orElseThrow(() -> ApiException.invalidField("venueId", "venue not found"));
	}

	/** Начало показа — в будущем, с точностью до секунды, как хранится в базе. */
	private Instant futureStart(Instant startsAt) {
		Instant start = startsAt.truncatedTo(ChronoUnit.SECONDS);
		if (!start.isAfter(clock.instant())) {
			throw ApiException.invalidField("startsAt", "must be in the future");
		}
		return start;
	}

	private static ApiException hasTickets(String message) {
		return new ApiException(HttpStatus.CONFLICT, "HAS_TICKETS", message);
	}

	private static String emptyToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
