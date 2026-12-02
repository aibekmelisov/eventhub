package com.eventhub.catalog;

import java.util.List;
import java.util.UUID;

/** Карточка в выдаче (раздел 7): название, категория, картинка и будущие показы, подходящие под фильтры. */
public record EventSummary(UUID id, String title, EventCategory category, String imageUrl,
		List<PerformanceSummary> performances) {
}
