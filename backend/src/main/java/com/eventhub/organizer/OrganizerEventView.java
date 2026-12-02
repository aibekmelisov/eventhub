package com.eventhub.organizer;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.eventhub.catalog.EventCategory;

/** Событие в кабинете организатора — с черновиками, скрытыми и всеми показами, в том числе прошедшими. */
public record OrganizerEventView(UUID id, String title, EventCategory category, String description, String imageUrl,
		boolean published, boolean hiddenByAdmin, Instant createdAt, List<OrganizerPerformanceView> performances) {
}
