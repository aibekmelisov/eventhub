package com.eventhub.catalog;

import java.time.Instant;
import java.util.UUID;

import com.eventhub.performances.Performance;
import com.eventhub.performances.VenueSummary;

/** Показ в карточке и на странице события: время в UTC и зал с часовым поясом. */
public record PerformanceSummary(UUID id, Instant startsAt, VenueSummary venue) {

	public static PerformanceSummary of(Performance performance) {
		return new PerformanceSummary(performance.getId(), performance.getStartsAt(), VenueSummary.of(performance.getVenue()));
	}

}
