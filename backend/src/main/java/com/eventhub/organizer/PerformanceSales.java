package com.eventhub.organizer;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.eventhub.bookings.BookingStatus;

/**
 * {@code GET /api/organizer/performances/{id}/bookings}: брони показа и число проданных мест (раздел 5).
 * {@code ticketsSold} и {@code revenueCents} считают только активные билеты: отменённые не проданы (BR-7).
 */
public record PerformanceSales(UUID performanceId, Instant startsAt, int ticketsSold, int revenueCents,
		List<Sale> bookings) {

	/** Бронь показа; у покупателя только имя — email организатору не нужен. */
	public record Sale(String reference, BookingStatus status, String customerName, int totalCents, Instant createdAt,
			Instant cancelledAt, List<SoldSeat> seats) {
	}

	public record SoldSeat(String row, int number, String zone, int priceCents) {
	}

}
