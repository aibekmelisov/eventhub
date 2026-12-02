package com.eventhub.organizer;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.eventhub.performances.VenueSummary;

/**
 * Показ в кабинете организатора: время, зал, цены всех зон зала ({@code null} — цена не задана),
 * сколько мест продано и есть ли вообще билеты. При {@code hasTickets} показ нельзя перенести,
 * сменить ему зал или удалить (раздел 6) — даже если все билеты отменены.
 */
public record OrganizerPerformanceView(UUID id, Instant startsAt, VenueSummary venue, List<ZonePriceView> zones,
		int ticketsSold, boolean hasTickets) {

	public record ZonePriceView(UUID zoneId, String name, int sortOrder, Integer priceCents) {
	}

}
