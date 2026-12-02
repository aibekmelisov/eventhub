package com.eventhub.admin;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code POST /api/admin/zones/{id}/seats}: места списком {@code row} и {@code number}, до 1000 за раз (раздел 12). */
public record SeatsRequest(@NotEmpty @Size(max = 1000) List<@NotNull @Valid SeatItem> seats) {

	public record SeatItem(@NotBlank @Size(max = 10) String row, @NotNull @Min(1) Integer number) {
	}

}
