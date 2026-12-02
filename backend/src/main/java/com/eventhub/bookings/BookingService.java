package com.eventhub.bookings;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.eventhub.auth.UserRepository;
import com.eventhub.common.ApiException;
import com.eventhub.common.DatabaseErrors;
import com.eventhub.performances.Performance;
import com.eventhub.performances.PerformanceRepository;
import com.eventhub.performances.Seat;
import com.eventhub.performances.SeatRepository;
import com.eventhub.performances.ZonePrice;
import com.eventhub.performances.ZonePriceRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Бронирование по шагам раздела 6. Шаги 1–2 (роль и тело запроса) проверяются до этого класса:
 * правилами Spring Security и Bean Validation. Шаги 3–9 — в методе {@link #book}.
 */
@Service
public class BookingService {

	/** Не больше 10 мест в одном заказе (раздел 12, вопрос 4). */
	public static final int MAX_SEATS = 10;

	private final PerformanceRepository performances;

	private final SeatRepository seats;

	private final ZonePriceRepository zonePrices;

	private final TicketRepository tickets;

	private final BookingRepository bookings;

	private final UserRepository users;

	private final BookingReferences references;

	private final Clock clock;

	public BookingService(PerformanceRepository performances, SeatRepository seats, ZonePriceRepository zonePrices,
			TicketRepository tickets, BookingRepository bookings, UserRepository users, BookingReferences references,
			Clock clock) {
		this.performances = performances;
		this.seats = seats;
		this.zonePrices = zonePrices;
		this.tickets = tickets;
		this.bookings = bookings;
		this.users = users;
		this.references = references;
		this.clock = clock;
	}

	/**
	 * Шаг 3: вся бронь — одна транзакция. Она открывается как {@code BEGIN IMMEDIATE} (см. {@code SqliteConfig}):
	 * запись в базу захватывается сразу, поэтому вторая бронь ждёт здесь, пока первая не зафиксируется,
	 * и потом уже видит её билеты. Любое исключение откатывает всё: место не продаётся ни частично, ни целиком.
	 */
	@Transactional
	@PreAuthorize("hasRole('CUSTOMER')")
	public BookingResponse book(UUID customerId, UUID performanceId, List<UUID> seatIds) {
		// Шаг 4: событие можно бронировать, показ ещё не начался (BR-6).
		Performance performance = performances.findById(performanceId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Performance not found"));
		if (!performance.getEvent().isVisibleInCatalog()) {
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "EVENT_NOT_BOOKABLE",
					"This event is not available for booking");
		}
		if (!performance.getStartsAt().isAfter(clock.instant())) {
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "PERFORMANCE_STARTED",
					"This performance has already started");
		}

		// Шаг 5: все места — из зала показа, и у их зон есть цена на этот показ.
		Map<UUID, Seat> seatsById = seats.findAllById(seatIds).stream()
				.collect(Collectors.toMap(Seat::getId, Function.identity()));
		Map<UUID, Integer> prices = zonePrices.findByPerformanceId(performanceId).stream()
				.collect(Collectors.toMap(price -> price.getId().getZoneId(), ZonePrice::getPriceCents));
		UUID venueId = performance.getVenue().getId();
		List<UUID> notBookable = seatIds.stream()
				.filter(seatId -> {
					Seat seat = seatsById.get(seatId);
					return seat == null || !seat.getVenue().getId().equals(venueId) || !prices.containsKey(seat.getZone().getId());
				})
				.toList();
		if (!notBookable.isEmpty()) {
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "PRICES_INCOMPLETE",
					"Some seats are not in this performance's venue or have no price", Map.of("seatIds", notBookable));
		}

		// Шаг 6: занятые места — 409 со списком; заказ не создаётся (BR-1, BR-7).
		Set<UUID> booked = tickets.findActiveSeatIds(performanceId);
		List<UUID> unavailable = seatIds.stream().filter(booked::contains).toList();
		if (!unavailable.isEmpty()) {
			throw seatUnavailable(unavailable);
		}

		// Шаги 7–8: бронь с новым референсом; цена каждого билета — цена зоны прямо сейчас (BR-4, BR-5).
		List<Seat> chosen = seatIds.stream().map(seatsById::get).toList();
		int totalCents = chosen.stream().mapToInt(seat -> prices.get(seat.getZone().getId())).sum();
		Booking booking = bookings.save(
				new Booking(references.next(), users.getReferenceById(customerId), performance, totalCents));
		List<Ticket> created = chosen.stream()
				.map(seat -> new Ticket(booking, performance, seat, prices.get(seat.getZone().getId())))
				.toList();

		// Шаг 9: страховка. save() только запоминает объекты, а INSERT уходит в базу при flush или commit —
		// там и всплывает нарушение индекса uq_active_ticket_per_seat. Делаем flush здесь, чтобы поймать его
		// и ответить 409, а не получить 500 из commit после выхода из метода.
		try {
			tickets.saveAllAndFlush(created);
		}
		catch (DataIntegrityViolationException e) {
			if (DatabaseErrors.isUniqueViolation(e)) {
				// Какое именно место заняли, неизвестно; интерфейс на 409 всё равно перезапрашивает карту (раздел 7).
				throw seatUnavailable(List.of());
			}
			throw e;
		}
		return BookingResponse.of(booking, created);
	}

	private static ApiException seatUnavailable(List<UUID> seatIds) {
		return new ApiException(HttpStatus.CONFLICT, "SEAT_UNAVAILABLE", "Some seats are already taken",
				Map.of("unavailableSeatIds", seatIds));
	}

}
