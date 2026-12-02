package com.eventhub.organizer;

import java.time.Instant;
import java.util.UUID;

/** {@code PATCH /api/organizer/performances/{id}}: новый зал и/или время; оба — только если у показа нет билетов. */
public record PerformancePatch(UUID venueId, Instant startsAt) {
}
