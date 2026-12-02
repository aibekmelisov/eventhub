package com.eventhub.admin;

import jakarta.validation.constraints.NotNull;

/** {@code PATCH /api/admin/events/{id}}: скрыть событие от покупателей или вернуть его. */
public record VisibilityRequest(@NotNull Boolean hiddenByAdmin) {
}
