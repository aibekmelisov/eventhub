package com.eventhub.admin;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** {@code PATCH /api/admin/venues/{id}}: меняются только переданные поля; пустыми они быть не могут. */
public record VenuePatch(
		@Size(max = 200) @Pattern(regexp = ".*\\S.*", message = "must not be blank") String name,
		@Size(max = 100) @Pattern(regexp = ".*\\S.*", message = "must not be blank") String city,
		@Size(max = 300) @Pattern(regexp = ".*\\S.*", message = "must not be blank") String address,
		String timezone) {
}
