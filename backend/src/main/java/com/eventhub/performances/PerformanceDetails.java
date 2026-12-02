package com.eventhub.performances;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.eventhub.catalog.EventCategory;

/** {@code GET /api/performances/{id}}: дата и время (UTC), зал с часовым поясом, зоны и цены (раздел 5). */
public record PerformanceDetails(UUID id, Instant startsAt, EventRef event, VenueSummary venue, List<ZoneWithPrice> zones) {

	public record EventRef(UUID id, String title, EventCategory category) {
	}

	/** Зона зала и её цена на этот показ в центах; {@code null}, если цена не задана. */
	public record ZoneWithPrice(UUID id, String name, int sortOrder, Integer priceCents) {
	}

}
