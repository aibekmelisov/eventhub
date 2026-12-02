package com.eventhub.catalog;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.eventhub.common.ApiException;
import com.eventhub.common.PageResponse;
import com.eventhub.performances.Performance;
import com.eventhub.performances.PerformanceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Каталог (раздел 6): поиск, страница события, список городов. «Сейчас» берётся из бина {@link Clock}. */
@Service
@Transactional(readOnly = true)
public class CatalogService {

	private final EventSearch search;

	private final EventRepository events;

	private final PerformanceRepository performances;

	private final Clock clock;

	public CatalogService(EventSearch search, EventRepository events, PerformanceRepository performances, Clock clock) {
		this.search = search;
		this.events = events;
		this.performances = performances;
		this.clock = clock;
	}

	/** Ничего не найдено — пустой {@code items} и {@code total = 0}, а не ошибка (FR-2). */
	public PageResponse<EventSummary> search(EventFilter filter, int page, int limit) {
		Instant now = clock.instant();
		long total = search.countEvents(filter, now);
		List<UUID> eventIds = total == 0 ? List.of() : search.findEventIds(filter, now, (page - 1) * limit, limit);
		if (eventIds.isEmpty()) {
			return new PageResponse<>(List.of(), total, page, limit);
		}
		Map<UUID, List<Performance>> byEvent = search.findPerformances(filter, now, eventIds).stream()
				.collect(Collectors.groupingBy(performance -> performance.getEvent().getId()));
		List<EventSummary> items = eventIds.stream()
				.map(eventId -> summary(byEvent.get(eventId)))
				.toList();
		return new PageResponse<>(items, total, page, limit);
	}

	/** Неопубликованное или скрытое событие для покупателя не существует: 404. */
	public EventDetails event(UUID eventId) {
		Event event = events.findById(eventId)
				.filter(Event::isVisibleInCatalog)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found"));
		List<PerformanceSummary> upcoming = performances.findUpcomingByEventId(eventId, clock.instant()).stream()
				.map(PerformanceSummary::of)
				.toList();
		return new EventDetails(event.getId(), event.getTitle(), event.getCategory(), event.getDescription(),
				event.getImageUrl(), upcoming);
	}

	public List<String> cities() {
		return search.findCities(clock.instant());
	}

	private static EventSummary summary(List<Performance> eventPerformances) {
		Event event = eventPerformances.get(0).getEvent();
		return new EventSummary(event.getId(), event.getTitle(), event.getCategory(), event.getImageUrl(),
				eventPerformances.stream().map(PerformanceSummary::of).toList());
	}

}
