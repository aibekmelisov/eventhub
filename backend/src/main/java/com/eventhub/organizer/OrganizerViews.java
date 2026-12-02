package com.eventhub.organizer;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.eventhub.bookings.TicketRepository;
import com.eventhub.catalog.Event;
import com.eventhub.performances.Performance;
import com.eventhub.performances.PerformanceRepository;
import com.eventhub.performances.SeatingZone;
import com.eventhub.performances.SeatingZoneRepository;
import com.eventhub.performances.VenueSummary;
import com.eventhub.performances.ZonePrice;
import com.eventhub.performances.ZonePriceId;
import com.eventhub.performances.ZonePriceRepository;
import org.springframework.stereotype.Component;

/**
 * Собирает ответы кабинета организатора. Несколько запросов на весь список (показы, зоны, цены, счётчики билетов),
 * а не запрос на каждый показ. Вызывается внутри транзакции сервиса.
 */
@Component
class OrganizerViews {

	private final PerformanceRepository performances;

	private final SeatingZoneRepository zones;

	private final ZonePriceRepository zonePrices;

	private final TicketRepository tickets;

	OrganizerViews(PerformanceRepository performances, SeatingZoneRepository zones, ZonePriceRepository zonePrices,
			TicketRepository tickets) {
		this.performances = performances;
		this.zones = zones;
		this.zonePrices = zonePrices;
		this.tickets = tickets;
	}

	List<OrganizerEventView> events(List<Event> events) {
		if (events.isEmpty()) {
			return List.of();
		}
		List<Performance> all = performances.findWithVenueByEventIds(events.stream().map(Event::getId).toList());
		Map<UUID, OrganizerPerformanceView> views = performanceViews(all).stream()
				.collect(Collectors.toMap(OrganizerPerformanceView::id, view -> view));
		Map<UUID, List<OrganizerPerformanceView>> byEvent = all.stream().collect(Collectors.groupingBy(
				performance -> performance.getEvent().getId(),
				Collectors.mapping(performance -> views.get(performance.getId()), Collectors.toList())));
		return events.stream()
				.map(event -> new OrganizerEventView(event.getId(), event.getTitle(), event.getCategory(),
						event.getDescription(), event.getImageUrl(), event.isPublished(), event.isHiddenByAdmin(),
						event.getCreatedAt(), byEvent.getOrDefault(event.getId(), List.of())))
				.toList();
	}

	OrganizerEventView event(Event event) {
		return events(List.of(event)).get(0);
	}

	OrganizerPerformanceView performance(Performance performance) {
		return performanceViews(List.of(performance)).get(0);
	}

	List<OrganizerPerformanceView> performanceViews(Collection<Performance> list) {
		if (list.isEmpty()) {
			return List.of();
		}
		List<UUID> performanceIds = list.stream().map(Performance::getId).toList();
		Map<UUID, List<SeatingZone>> zonesByVenue = zones
				.findByVenueIdInOrderBySortOrderAscNameAsc(list.stream().map(p -> p.getVenue().getId()).distinct().toList())
				.stream()
				.collect(Collectors.groupingBy(zone -> zone.getVenue().getId()));
		Map<ZonePriceId, Integer> prices = zonePrices.findByPerformanceIds(performanceIds).stream()
				.collect(Collectors.toMap(ZonePrice::getId, ZonePrice::getPriceCents));
		Map<UUID, long[]> ticketCounts = tickets.countByPerformanceIds(performanceIds).stream()
				.collect(Collectors.toMap(row -> (UUID) row[0],
						row -> new long[] {((Number) row[1]).longValue(), ((Number) row[2]).longValue()}));
		return list.stream().map(performance -> {
			List<OrganizerPerformanceView.ZonePriceView> zoneViews = zonesByVenue
					.getOrDefault(performance.getVenue().getId(), List.of()).stream()
					.map(zone -> new OrganizerPerformanceView.ZonePriceView(zone.getId(), zone.getName(),
							zone.getSortOrder(), prices.get(new ZonePriceId(performance.getId(), zone.getId()))))
					.toList();
			long[] counts = ticketCounts.getOrDefault(performance.getId(), new long[] {0, 0});
			return new OrganizerPerformanceView(performance.getId(), performance.getStartsAt(),
					VenueSummary.of(performance.getVenue()), zoneViews, (int) counts[1], counts[0] > 0);
		}).toList();
	}

}
