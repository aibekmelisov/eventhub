package com.eventhub.performances;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.eventhub.bookings.TicketRepository;
import com.eventhub.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Страница показа: сведения о показе и карта мест. Показы неопубликованных и скрытых событий — 404. */
@Service
@Transactional(readOnly = true)
public class PerformanceService {

	private final PerformanceRepository performances;

	private final SeatingZoneRepository zones;

	private final ZonePriceRepository zonePrices;

	private final SeatRepository seats;

	private final TicketRepository tickets;

	public PerformanceService(PerformanceRepository performances, SeatingZoneRepository zones,
			ZonePriceRepository zonePrices, SeatRepository seats, TicketRepository tickets) {
		this.performances = performances;
		this.zones = zones;
		this.zonePrices = zonePrices;
		this.seats = seats;
		this.tickets = tickets;
	}

	public PerformanceDetails details(UUID performanceId) {
		Performance performance = visiblePerformance(performanceId);
		Map<UUID, Integer> prices = zonePrices.findByPerformanceId(performanceId).stream()
				.collect(Collectors.toMap(price -> price.getId().getZoneId(), ZonePrice::getPriceCents));
		List<PerformanceDetails.ZoneWithPrice> zoneList = zones
				.findByVenueIdOrderBySortOrderAscNameAsc(performance.getVenue().getId()).stream()
				.map(zone -> new PerformanceDetails.ZoneWithPrice(zone.getId(), zone.getName(), zone.getSortOrder(),
						prices.get(zone.getId())))
				.toList();
		var event = performance.getEvent();
		return new PerformanceDetails(performance.getId(), performance.getStartsAt(),
				new PerformanceDetails.EventRef(event.getId(), event.getTitle(), event.getCategory()),
				VenueSummary.of(performance.getVenue()), zoneList);
	}

	/** Карта мест: два запроса — все места зала и занятые на этот показ, без запроса на каждое место. */
	public List<SeatView> seatMap(UUID performanceId) {
		Performance performance = visiblePerformance(performanceId);
		Set<UUID> booked = tickets.findActiveSeatIds(performanceId);
		return seats.findSeatMap(performance.getVenue().getId()).stream()
				.map(seat -> new SeatView(seat.getId(), seat.getRowLabel(), seat.getSeatNumber(), seat.getZone().getId(),
						booked.contains(seat.getId()) ? SeatStatus.BOOKED : SeatStatus.AVAILABLE))
				.toList();
	}

	private Performance visiblePerformance(UUID performanceId) {
		return performances.findById(performanceId)
				.filter(performance -> performance.getEvent().isVisibleInCatalog())
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Performance not found"));
	}

}
