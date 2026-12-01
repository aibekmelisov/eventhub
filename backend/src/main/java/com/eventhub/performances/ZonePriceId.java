package com.eventhub.performances;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Составной ключ цены: показ и зона (первичный ключ таблицы {@code zone_prices}). */
@Embeddable
public class ZonePriceId implements Serializable {

	@Column(name = "performance_id", nullable = false)
	private UUID performanceId;

	@Column(name = "zone_id", nullable = false)
	private UUID zoneId;

	protected ZonePriceId() {
	}

	public ZonePriceId(UUID performanceId, UUID zoneId) {
		this.performanceId = performanceId;
		this.zoneId = zoneId;
	}

	public UUID getPerformanceId() {
		return performanceId;
	}

	public UUID getZoneId() {
		return zoneId;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof ZonePriceId that
				&& Objects.equals(performanceId, that.performanceId)
				&& Objects.equals(zoneId, that.zoneId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(performanceId, zoneId);
	}

}
