package com.eventhub.performances;

import java.util.Comparator;
import java.util.UUID;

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

/**
 * Место в зале (таблица {@code seats}). Статуса «занято» у места нет:
 * занятость считается по активным билетам конкретного показа.
 */
@Entity
@Table(name = "seats")
public class Seat extends TimestampedEntity {

	/** Порядок карты мест: зона, ряд (сначала по длине подписи, чтобы «2» шёл раньше «10»), номер. */
	public static final Comparator<Seat> MAP_ORDER = Comparator
			.comparingInt((Seat seat) -> seat.getZone().getSortOrder())
			.thenComparingInt(seat -> seat.getRowLabel().length())
			.thenComparing(Seat::getRowLabel)
			.thenComparingInt(Seat::getSeatNumber);

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "venue_id", nullable = false)
	private Venue venue;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "zone_id", nullable = false)
	private SeatingZone zone;

	@Column(name = "row_label", nullable = false)
	private String rowLabel;

	@Column(name = "seat_number", nullable = false)
	private int seatNumber;

	protected Seat() {
	}

	public Seat(Venue venue, SeatingZone zone, String rowLabel, int seatNumber) {
		this.venue = venue;
		this.zone = zone;
		this.rowLabel = rowLabel;
		this.seatNumber = seatNumber;
	}

	public UUID getId() {
		return id;
	}

	public Venue getVenue() {
		return venue;
	}

	public SeatingZone getZone() {
		return zone;
	}

	public void setZone(SeatingZone zone) {
		this.zone = zone;
	}

	public String getRowLabel() {
		return rowLabel;
	}

	public void setRowLabel(String rowLabel) {
		this.rowLabel = rowLabel;
	}

	public int getSeatNumber() {
		return seatNumber;
	}

	public void setSeatNumber(int seatNumber) {
		this.seatNumber = seatNumber;
	}

}
