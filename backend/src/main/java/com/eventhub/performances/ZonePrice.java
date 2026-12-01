package com.eventhub.performances;

import com.eventhub.common.TimestampedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

/** Цена зоны на конкретный показ, в евроцентах (таблица {@code zone_prices}). */
@Entity
@Table(name = "zone_prices")
public class ZonePrice extends TimestampedEntity {

	@EmbeddedId
	private ZonePriceId id;

	@MapsId("performanceId")
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "performance_id", nullable = false)
	private Performance performance;

	@MapsId("zoneId")
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "zone_id", nullable = false)
	private SeatingZone zone;

	@Column(name = "price_cents", nullable = false)
	private int priceCents;

	protected ZonePrice() {
	}

	public ZonePrice(Performance performance, SeatingZone zone, int priceCents) {
		this.id = new ZonePriceId(performance.getId(), zone.getId());
		this.performance = performance;
		this.zone = zone;
		this.priceCents = priceCents;
	}

	public ZonePriceId getId() {
		return id;
	}

	public Performance getPerformance() {
		return performance;
	}

	public SeatingZone getZone() {
		return zone;
	}

	public int getPriceCents() {
		return priceCents;
	}

	public void setPriceCents(int priceCents) {
		this.priceCents = priceCents;
	}

}
