package com.eventhub.performances;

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

/** Зона зала: партер, балкон и так далее (таблица {@code seating_zones}). */
@Entity
@Table(name = "seating_zones")
public class SeatingZone extends TimestampedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "venue_id", nullable = false)
	private Venue venue;

	@Column(nullable = false)
	private String name;

	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	protected SeatingZone() {
	}

	public SeatingZone(Venue venue, String name, int sortOrder) {
		this.venue = venue;
		this.name = name;
		this.sortOrder = sortOrder;
	}

	public UUID getId() {
		return id;
	}

	public Venue getVenue() {
		return venue;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	public void setSortOrder(int sortOrder) {
		this.sortOrder = sortOrder;
	}

}
