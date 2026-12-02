package com.eventhub.organizer;

import java.time.Instant;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** {@code POST /api/organizer/events/{id}/performances}: зал и начало показа (ISO 8601 в UTC, в будущем). */
public record PerformanceRequest(@NotNull UUID venueId, @NotNull Instant startsAt) {
}
