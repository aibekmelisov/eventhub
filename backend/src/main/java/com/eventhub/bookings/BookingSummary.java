package com.eventhub.bookings;

import java.time.Instant;
import java.util.UUID;

import com.eventhub.performances.PerformanceDetails.EventRef;
import com.eventhub.performances.VenueSummary;

/**
 * Бронь в списке «Мои бронирования»: референс, статус, событие, время показа (UTC) и зал с городом
 * и часовым поясом, число билетов и сумма в центах.
 */
public record BookingSummary(String reference, BookingStatus status, EventRef event, UUID performanceId,
		Instant startsAt, VenueSummary venue, int ticketCount, int totalCents, String currency) {

	static BookingSummary of(Booking booking, int ticketCount) {
		var performance = booking.getPerformance();
		var event = performance.getEvent();
		return new BookingSummary(booking.getReference(), booking.getStatus(),
				new EventRef(event.getId(), event.getTitle(), event.getCategory()), performance.getId(),
				performance.getStartsAt(), VenueSummary.of(performance.getVenue()), ticketCount, booking.getTotalCents(),
				BookingResponse.CURRENCY);
	}

}
