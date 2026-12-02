package com.eventhub.catalog;

import java.util.List;
import java.util.UUID;

/** {@code GET /api/events/{id}}: событие и список его будущих показов (раздел 5). */
public record EventDetails(UUID id, String title, EventCategory category, String description, String imageUrl,
		List<PerformanceSummary> performances) {
}
