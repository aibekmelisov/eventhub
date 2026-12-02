package com.eventhub.catalog;

import java.time.Instant;
import java.util.UUID;

import com.eventhub.common.ItemsResponse;
import com.eventhub.common.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Каталог (раздел 5); открыт всем, включая гостей. */
@RestController
@RequestMapping("/api")
public class CatalogController {

	private final CatalogService catalog;

	public CatalogController(CatalogService catalog) {
		this.catalog = catalog;
	}

	/**
	 * Поиск: только опубликованные, не скрытые и с будущим показом. {@code from} и {@code to} — ISO 8601 в UTC,
	 * например {@code 2026-12-05T18:00:00Z}. Страницы: {@code page} с 1, {@code limit} по умолчанию 20, максимум 100.
	 */
	@GetMapping("/events")
	public PageResponse<EventSummary> search(
			@RequestParam(required = false) String q,
			@RequestParam(required = false) String city,
			@RequestParam(required = false) Instant from,
			@RequestParam(required = false) Instant to,
			@RequestParam(required = false) EventCategory category,
			@RequestParam(defaultValue = "1") @Min(1) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
		return catalog.search(EventFilter.of(q, city, from, to, category), page, limit);
	}

	@GetMapping("/events/{id}")
	public EventDetails event(@PathVariable UUID id) {
		return catalog.event(id);
	}

	@GetMapping("/cities")
	public ItemsResponse<String> cities() {
		return new ItemsResponse<>(catalog.cities());
	}

}
