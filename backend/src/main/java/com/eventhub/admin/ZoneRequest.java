package com.eventhub.admin;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code POST /api/admin/venues/{id}/zones}: название и порядок зоны на карте (по умолчанию 0). */
public record ZoneRequest(@NotBlank @Size(max = 100) String name, @Min(0) Integer sortOrder) {
}
