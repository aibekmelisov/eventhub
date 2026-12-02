package com.eventhub.bookings;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code POST /api/bookings}: показ и от 1 до 10 уникальных мест (раздел 5, раздел 12 вопрос 4). */
public record BookingRequest(
		@NotNull UUID performanceId,
		@NotNull @Size(min = 1, max = BookingService.MAX_SEATS) List<@NotNull UUID> seatIds) {

	public boolean hasDuplicateSeats() {
		return seatIds.stream().distinct().count() != seatIds.size();
	}

}
