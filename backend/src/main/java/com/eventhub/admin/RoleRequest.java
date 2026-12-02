package com.eventhub.admin;

import com.eventhub.auth.Role;
import jakarta.validation.constraints.NotNull;

/** {@code PATCH /api/admin/users/{id}/role}: {@code ORGANIZER} или {@code CUSTOMER}. */
public record RoleRequest(@NotNull Role role) {
}
