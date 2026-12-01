package com.eventhub.bookings;

import java.util.UUID;

import com.eventhub.common.TimestampedEntity;
import com.eventhub.performances.Performance;
import com.eventhub.performances.Seat;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Билет: одно место в одной брони на один показ (таблица {@code tickets}).
 * {@code performance} дублирует показ брони намеренно: на нём держится индекс {@code uq_active_ticket_per_seat}.
 */
@Entity
@Table(name = "tickets")
public class Ticket extends TimestampedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "booking_id", nullable = false)
	private Booking booking;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "performance_id", nullable = false)
	private Performance performance;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "seat_id", nullable = false)
	private Seat seat;

	/** Цена на момент бронирования в евроцентах; не меняется вместе с ценой зоны (BR-5). */
	@Column(name = "price_cents", nullable = false)
	private int priceCents;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private TicketStatus status;

	protected Ticket() {
	}

	public Ticket(Booking booking, Performance performance, Seat seat, int priceCents) {
		this.booking = booking;
		this.performance = performance;
		this.seat = seat;
		this.priceCents = priceCents;
		this.status = TicketStatus.ACTIVE;
	}

	public UUID getId() {
		return id;
	}

	public Booking getBooking() {
		return booking;
	}

	public Performance getPerformance() {
		return performance;
	}

	public Seat getSeat() {
		return seat;
	}

	public int getPriceCents() {
		return priceCents;
	}

	public TicketStatus getStatus() {
		return status;
	}

	public void setStatus(TicketStatus status) {
		this.status = status;
	}

}
