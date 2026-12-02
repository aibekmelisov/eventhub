package com.eventhub.bookings;

import java.util.List;
import java.util.UUID;

/**
 * Созданная бронь (раздел 5): референс, статус, сумма в центах, валюта и билеты —
 * у каждого место (ряд, номер, зона) и цена на момент брони.
 */
public record BookingResponse(String reference, BookingStatus status, UUID performanceId, int totalCents,
		String currency, List<TicketView> tickets) {

	public static final String CURRENCY = "EUR";

	public record TicketView(UUID id, UUID seatId, String row, int number, String zone, int priceCents) {

		static TicketView of(Ticket ticket) {
			var seat = ticket.getSeat();
			return new TicketView(ticket.getId(), seat.getId(), seat.getRowLabel(), seat.getSeatNumber(),
					seat.getZone().getName(), ticket.getPriceCents());
		}

	}

	static BookingResponse of(Booking booking, List<Ticket> tickets) {
		return new BookingResponse(booking.getReference(), booking.getStatus(), booking.getPerformance().getId(),
				booking.getTotalCents(), CURRENCY, tickets.stream().map(TicketView::of).toList());
	}

}
