package com.eventhub.performances;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import com.eventhub.catalog.Event;
import com.eventhub.common.TimestampedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Показ события: дата, время и зал (таблица {@code performances}). */
@Entity
@Table(name = "performances")
public class Performance extends TimestampedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "event_id", nullable = false)
	private Event event;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "venue_id", nullable = false)
	private Venue venue;

	/** Начало показа в UTC, до секунды: PostgreSQL хранит микросекунды, а API и поиск работают с целыми секундами. */
	@Column(name = "starts_at", nullable = false)
	private Instant startsAt;

	protected Performance() {
	}

	public Performance(Event event, Venue venue, Instant startsAt) {
		this.event = event;
		this.venue = venue;
		this.startsAt = startsAt.truncatedTo(ChronoUnit.SECONDS);
	}

	public UUID getId() {
		return id;
	}

	public Event getEvent() {
		return event;
	}

	public Venue getVenue() {
		return venue;
	}

	public void setVenue(Venue venue) {
		this.venue = venue;
	}

	public Instant getStartsAt() {
		return startsAt;
	}

	public void setStartsAt(Instant startsAt) {
		this.startsAt = startsAt.truncatedTo(ChronoUnit.SECONDS);
	}

}
