package com.eventhub.bookings;

import java.time.Instant;
import java.util.UUID;

import com.eventhub.auth.User;
import com.eventhub.common.TimestampedEntity;
import com.eventhub.performances.Performance;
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

/** Бронирование (заказ) покупателя на один показ (таблица {@code bookings}). */
@Entity
@Table(name = "bookings")
public class Booking extends TimestampedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	/** Референс из 8 символов алфавита Crockford, например {@code 7KQ3M9XD}. */
	@Column(nullable = false, unique = true)
	private String reference;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "customer_id", nullable = false)
	private User customer;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "performance_id", nullable = false)
	private Performance performance;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private BookingStatus status;

	/** Сумма цен билетов в евроцентах (BR-4). */
	@Column(name = "total_cents", nullable = false)
	private int totalCents;

	@Column(name = "cancelled_at")
	private Instant cancelledAt;

	protected Booking() {
	}

	public Booking(String reference, User customer, Performance performance, int totalCents) {
		this.reference = reference;
		this.customer = customer;
		this.performance = performance;
		this.totalCents = totalCents;
		this.status = BookingStatus.CONFIRMED;
	}

	public UUID getId() {
		return id;
	}

	public String getReference() {
		return reference;
	}

	public User getCustomer() {
		return customer;
	}

	public Performance getPerformance() {
		return performance;
	}

	public BookingStatus getStatus() {
		return status;
	}

	public void setStatus(BookingStatus status) {
		this.status = status;
	}

	public int getTotalCents() {
		return totalCents;
	}

	public Instant getCancelledAt() {
		return cancelledAt;
	}

	public void setCancelledAt(Instant cancelledAt) {
		this.cancelledAt = cancelledAt;
	}

}
