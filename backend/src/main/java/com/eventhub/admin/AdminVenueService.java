package com.eventhub.admin;

import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.eventhub.bookings.TicketRepository;
import com.eventhub.common.ApiException;
import com.eventhub.common.DatabaseErrors;
import com.eventhub.common.PageResponse;
import com.eventhub.performances.Performance;
import com.eventhub.performances.PerformanceRepository;
import com.eventhub.performances.Seat;
import com.eventhub.performances.SeatRepository;
import com.eventhub.performances.SeatingZone;
import com.eventhub.performances.SeatingZoneRepository;
import com.eventhub.performances.Venue;
import com.eventhub.performances.VenueRepository;
import com.eventhub.performances.ZonePriceRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Залы, зоны и места (раздел 5, кабинет администратора). Каждое изменение — одна транзакция с блокировкой строк:
 * удаление зала блокирует зал и его показы, удаление места — само место, поэтому бронь не вклинится между
 * проверкой «есть билеты» и удалением.
 */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class AdminVenueService {

	private final VenueRepository venues;
	private final SeatingZoneRepository zones;
	private final SeatRepository seats;
	private final PerformanceRepository performances;
	private final ZonePriceRepository zonePrices;
	private final TicketRepository tickets;

	public AdminVenueService(VenueRepository venues, SeatingZoneRepository zones, SeatRepository seats,
			PerformanceRepository performances, ZonePriceRepository zonePrices, TicketRepository tickets) {
		this.venues = venues;
		this.zones = zones;
		this.seats = seats;
		this.performances = performances;
		this.zonePrices = zonePrices;
		this.tickets = tickets;
	}

	@Transactional(readOnly = true)
	public PageResponse<AdminVenueView> venues(int page, int limit) {
		Page<Venue> found = venues.findAllByOrderByCityAscNameAscIdAsc(PageRequest.of(page - 1, limit));
		return new PageResponse<>(views(found.getContent()), found.getTotalElements(), page, limit);
	}

	@Transactional
	public AdminVenueView createVenue(VenueRequest body) {
		Venue venue = venues.save(new Venue(body.name().trim(), body.city().trim(), body.address().trim(),
				timezone(body.timezone())));
		return view(venue);
	}

	@Transactional
	public AdminVenueView updateVenue(UUID venueId, VenuePatch body) {
		Venue venue = venueForUpdate(venueId);
		if (body.name() != null) {
			venue.setName(body.name().trim());
		}
		if (body.city() != null) {
			venue.setCity(body.city().trim());
		}
		if (body.address() != null) {
			venue.setAddress(body.address().trim());
		}
		if (body.timezone() != null) {
			venue.setTimezone(timezone(body.timezone()));
		}
		return view(venue);
	}

	/**
	 * Удалить зал, если ни на один его показ и ни на одно его место нет билетов (любых). Все внешние ключи —
	 * {@code ON DELETE RESTRICT}, поэтому удаляем от зависимых к главному, в одной транзакции:
	 * цены показов и зон → показы → места → зоны → зал. Броней без билетов не бывает, их удалять не нужно.
	 */
	@Transactional
	public void deleteVenue(UUID venueId) {
		Venue venue = venueForUpdate(venueId);
		List<Performance> venuePerformances = performances.findByVenueIdForUpdate(venueId); // дождаться начатых броней и не пустить новые
		if (tickets.existsByVenueId(venueId)) {
			throw hasTickets("This venue has tickets and cannot be deleted");
		}
		zonePrices.deleteByVenueId(venueId);
		performances.deleteAll(venuePerformances); // уходит в базу перед следующим запросом: он делает flush
		seats.deleteByVenueId(venueId);
		zones.deleteByVenueId(venueId);
		venues.delete(venue);
	}

	@Transactional
	public AdminVenueView addZone(UUID venueId, ZoneRequest body) {
		Venue venue = venueForShare(venueId);
		zones.save(new SeatingZone(venue, body.name().trim(), body.sortOrder() == null ? 0 : body.sortOrder()));
		return view(venue);
	}

	/**
	 * Добавить места в зону. Ряд и номер уникальны в пределах зала (UNIQUE в V1__schema.sql): дубль — 400, а не 500.
	 * Дубли ищем до вставки; если параллельный запрос успел вставить то же место, сработает индекс — тоже 400.
	 */
	@Transactional
	public AdminVenueView addSeats(UUID zoneId, SeatsRequest body) {
		SeatingZone zone = zones.findById(zoneId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Zone not found"));
		Venue venue = venueForShare(zone.getVenue().getId()); // пока идёт вставка, зал не удалят
		Set<String> taken = seats.findLabelsByVenueId(venue.getId()).stream()
				.map(row -> key((String) row[0], (Integer) row[1]))
				.collect(Collectors.toSet());
		Set<String> requested = new HashSet<>();
		for (int i = 0; i < body.seats().size(); i++) {
			SeatsRequest.SeatItem item = body.seats().get(i);
			String label = item.row().trim() + item.number();
			String key = key(item.row().trim(), item.number());
			if (!requested.add(key)) {
				throw ApiException.invalidField("seats[" + i + "]", "seat " + label + " is listed twice");
			}
			if (taken.contains(key)) {
				throw ApiException.invalidField("seats[" + i + "]", "seat " + label + " already exists in this venue");
			}
		}
		List<Seat> created = body.seats().stream()
				.map(item -> new Seat(venue, zone, item.row().trim(), item.number()))
				.toList();
		try {
			seats.saveAllAndFlush(created);
		}
		catch (DataIntegrityViolationException e) {
			if (DatabaseErrors.isUniqueViolation(e)) {
				throw ApiException.invalidField("seats", "some of these seats already exist in this venue");
			}
			throw e;
		}
		return view(venue);
	}

	/** Удалить место, если на него нет ни одного билета (любого): отменённый билет тоже хранит историю. */
	@Transactional
	public void deleteSeat(UUID seatId) {
		Seat seat = seats.findByIdForUpdate(seatId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Seat not found"));
		if (tickets.existsBySeatId(seatId)) {
			throw hasTickets("This seat has tickets and cannot be deleted");
		}
		seats.delete(seat);
	}

	private AdminVenueView view(Venue venue) {
		return views(List.of(venue)).get(0);
	}

	/** Залы с зонами и местами: три запроса на весь список, а не на каждый зал. */
	private List<AdminVenueView> views(List<Venue> list) {
		if (list.isEmpty()) {
			return List.of();
		}
		List<UUID> venueIds = list.stream().map(Venue::getId).toList();
		Map<UUID, List<SeatingZone>> zonesByVenue = zones.findByVenueIdInOrderBySortOrderAscNameAsc(venueIds).stream()
				.collect(Collectors.groupingBy(zone -> zone.getVenue().getId()));
		Map<UUID, List<Seat>> seatsByZone = seats.findByVenueIds(venueIds).stream()
				.sorted(Seat.MAP_ORDER)
				.collect(Collectors.groupingBy(seat -> seat.getZone().getId()));
		Set<UUID> withTickets = tickets.findSeatIdsWithTickets(venueIds);
		return list.stream().map(venue -> {
			List<AdminVenueView.ZoneView> zoneViews = zonesByVenue.getOrDefault(venue.getId(), List.of()).stream()
					.map(zone -> new AdminVenueView.ZoneView(zone.getId(), zone.getName(), zone.getSortOrder(),
							seatsByZone.getOrDefault(zone.getId(), List.of()).stream()
									.map(seat -> new AdminVenueView.SeatView(seat.getId(), seat.getRowLabel(),
											seat.getSeatNumber(), withTickets.contains(seat.getId())))
									.toList()))
					.toList();
			boolean venueHasTickets = zoneViews.stream()
					.flatMap(zone -> zone.seats().stream())
					.anyMatch(AdminVenueView.SeatView::hasTickets);
			return new AdminVenueView(venue.getId(), venue.getName(), venue.getCity(), venue.getAddress(),
					venue.getTimezone(), venueHasTickets, zoneViews);
		}).toList();
	}

	private Venue venueForUpdate(UUID venueId) {
		return venues.findByIdForUpdate(venueId).orElseThrow(AdminVenueService::venueNotFound);
	}

	private Venue venueForShare(UUID venueId) {
		return venues.findByIdForShare(venueId).orElseThrow(AdminVenueService::venueNotFound);
	}

	private static ApiException venueNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Venue not found");
	}

	/** Часовой пояс зала — идентификатор IANA, по которому Java умеет переводить время: иначе 400. */
	private static String timezone(String value) {
		String timezone = value.trim();
		if (!ZoneId.getAvailableZoneIds().contains(timezone)) {
			throw ApiException.invalidField("timezone", "must be an IANA time zone such as Asia/Bishkek");
		}
		return timezone;
	}

	private static String key(String row, int number) {
		return row + "\u0000" + number;
	}

	private static ApiException hasTickets(String message) {
		return new ApiException(HttpStatus.CONFLICT, "HAS_TICKETS", message);
	}

}
