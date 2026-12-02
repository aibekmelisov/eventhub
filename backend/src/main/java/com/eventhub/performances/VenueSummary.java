package com.eventhub.performances;

import java.util.UUID;

/** Зал в ответах API; {@code timezone} нужен, чтобы показать время показа в поясе зала. */
public record VenueSummary(UUID id, String name, String city, String address, String timezone) {

	public static VenueSummary of(Venue venue) {
		return new VenueSummary(venue.getId(), venue.getName(), venue.getCity(), venue.getAddress(), venue.getTimezone());
	}

}
