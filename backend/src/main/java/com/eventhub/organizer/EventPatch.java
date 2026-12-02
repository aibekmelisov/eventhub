package com.eventhub.organizer;

import com.eventhub.catalog.EventCategory;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * {@code PATCH /api/organizer/events/{id}}: меняются только переданные поля. Пустая строка в {@code description}
 * или {@code imageUrl} стирает значение. {@code published} — опубликовать или снять с публикации (раздел 6).
 */
public record EventPatch(
		@Size(max = 200) @Pattern(regexp = ".*\\S.*", message = "must not be blank") String title,
		EventCategory category,
		@Size(max = 5000) String description,
		@Size(max = 2000) @Pattern(regexp = "(https://\\S+)?", message = "must be an https:// URL") String imageUrl,
		Boolean published) {
}
