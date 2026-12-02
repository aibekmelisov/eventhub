package com.eventhub.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code POST /api/admin/venues}. Часовой пояс — идентификатор IANA, например {@code Asia/Bishkek}. */
public record VenueRequest(
		@NotBlank @Size(max = 200) String name,
		@NotBlank @Size(max = 100) String city,
		@NotBlank @Size(max = 300) String address,
		@NotBlank String timezone) {
}
