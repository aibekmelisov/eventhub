package com.eventhub.bookings;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import com.eventhub.performances.PerformanceDetails.EventRef;
import com.eventhub.performances.Seat;
import com.eventhub.performances.VenueSummary;

/**
 * Бронь целиком (раздел 5): ответ на создание, просмотр и отмену. Референс, статус, событие, показ, зал,
 * сумма в центах, валюта, билеты — у каждого место (ряд, номер, зона) и цена на момент брони, —
 * а также время создания и отмены ({@code null}, если бронь не отменена).
 */
public record BookingResponse(String reference, BookingStatus status, EventRef event, UUID performanceId,
		Instant startsAt, VenueSummary venue, int totalCents, String currency, List<TicketView> tickets,
		Instant createdAt, Instant cancelledAt) {

	public static final String CURRENCY = "EUR";

	/** Билеты по порядку карты мест: зона, ряд (сначала по длине подписи), номер. */
	private static final Comparator<Ticket> SEAT_ORDER = Comparator
			.comparingInt((Ticket ticket) -> ticket.getSeat().getZone().getSortOrder())
			.thenComparingInt(ticket -> ticket.getSeat().getRowLabel().length())
			.thenComparing(ticket -> ticket.getSeat().getRowLabel())
			.thenComparingInt(ticket -> ticket.getSeat().getSeatNumber());

	public record TicketView(UUID id, UUID seatId, String row, int number, String zone, int priceCents) {

		static TicketView of(Ticket ticket) {
			Seat seat = ticket.getSeat();
			return new TicketView(ticket.getId(), seat.getId(), seat.getRowLabel(), seat.getSeatNumber(),
					seat.getZone().getName(), ticket.getPriceCents());
		}

	}

	static BookingResponse of(Booking booking, List<Ticket> tickets) {
		var performance = booking.getPerformance();
		var event = performance.getEvent();
		return new BookingResponse(booking.getReference(), booking.getStatus(),
				new EventRef(event.getId(), event.getTitle(), event.getCategory()), performance.getId(),
				performance.getStartsAt(), VenueSummary.of(performance.getVenue()), booking.getTotalCents(), CURRENCY,
				tickets.stream().sorted(SEAT_ORDER).map(TicketView::of).toList(),
				booking.getCreatedAt(), booking.getCancelledAt());
	}

}
