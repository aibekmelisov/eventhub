package com.eventhub.catalog;

import java.time.Instant;

/**
 * Фильтры каталога (раздел 6): {@code q} — часть названия, {@code city} — город зала (оба без учёта регистра),
 * {@code from}/{@code to} — границы начала показа включительно, {@code category}. {@code null} — фильтр не задан.
 */
public record EventFilter(String q, String city, Instant from, Instant to, EventCategory category) {

	public static EventFilter of(String q, String city, Instant from, Instant to, EventCategory category) {
		return new EventFilter(blankToNull(q), blankToNull(city), from, to, category);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
