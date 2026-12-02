package com.eventhub.organizer;

import com.eventhub.catalog.EventCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** {@code POST /api/organizer/events}: новое событие, всегда черновиком. Картинка — только https (раздел 8). */
public record EventRequest(
		@NotBlank @Size(max = 200) String title,
		@NotNull EventCategory category,
		@Size(max = 5000) String description,
		@Size(max = 2000) @Pattern(regexp = "https://\\S+", message = "must be an https:// URL") String imageUrl) {
}
