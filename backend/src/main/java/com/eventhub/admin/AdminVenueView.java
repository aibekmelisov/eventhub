package com.eventhub.admin;

import java.util.List;
import java.util.UUID;

/**
 * Зал в кабинете администратора — с зонами и местами для редактора зала (раздел 7).
 * {@code hasTickets}: на зал или место есть хоть один билет (любой) — тогда удалить нельзя.
 */
public record AdminVenueView(UUID id, String name, String city, String address, String timezone, boolean hasTickets,
		List<ZoneView> zones) {

	public record ZoneView(UUID id, String name, int sortOrder, List<SeatView> seats) {
	}

	public record SeatView(UUID id, String row, int number, boolean hasTickets) {
	}

}
