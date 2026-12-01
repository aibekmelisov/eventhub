package com.eventhub.bookings;

/** Место занято на показ, только пока у него есть билет со статусом {@code ACTIVE}. */
public enum TicketStatus {
	ACTIVE, CANCELLED
}
