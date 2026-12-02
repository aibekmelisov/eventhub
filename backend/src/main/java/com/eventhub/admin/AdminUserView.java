package com.eventhub.admin;

import java.time.Instant;
import java.util.UUID;

import com.eventhub.auth.Role;
import com.eventhub.auth.User;

public record AdminUserView(UUID id, String name, String email, Role role, Instant createdAt) {

	static AdminUserView of(User user) {
		return new AdminUserView(user.getId(), user.getName(), user.getEmail(), user.getRole(), user.getCreatedAt());
	}

}
