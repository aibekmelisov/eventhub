package com.eventhub.admin;

import java.time.Instant;
import java.util.UUID;

import com.eventhub.catalog.Event;
import com.eventhub.catalog.EventCategory;

/** Событие в кабинете администратора: все, включая черновики и скрытые. */
public record AdminEventView(UUID id, String title, EventCategory category, Organizer organizer, boolean published,
		boolean hiddenByAdmin, Instant createdAt) {

	public record Organizer(UUID id, String name, String email) {
	}

	static AdminEventView of(Event event) {
		var organizer = event.getOrganizer();
		return new AdminEventView(event.getId(), event.getTitle(), event.getCategory(),
				new Organizer(organizer.getId(), organizer.getName(), organizer.getEmail()),
				event.isPublished(), event.isHiddenByAdmin(), event.getCreatedAt());
	}

}
