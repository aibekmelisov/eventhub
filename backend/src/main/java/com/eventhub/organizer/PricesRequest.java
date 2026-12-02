package com.eventhub.organizer;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * {@code PUT /api/organizer/performances/{id}/prices}: цены зон зала в центах. Переданные зоны получают новую цену,
 * остальные не меняются. Уже купленные билеты сохраняют свою цену (BR-5).
 */
public record PricesRequest(@NotEmpty List<@NotNull @Valid ZonePriceItem> prices) {

	public record ZonePriceItem(@NotNull UUID zoneId, @NotNull @Min(0) Integer priceCents) {
	}

	public boolean hasDuplicateZones() {
		return prices.stream().map(ZonePriceItem::zoneId).distinct().count() != prices.size();
	}

}
