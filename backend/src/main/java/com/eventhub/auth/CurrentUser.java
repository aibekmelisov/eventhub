package com.eventhub.auth;

import java.util.UUID;

/**
 * Вошедший пользователь: хранится в контексте Spring Security и отдаётся как профиль в {@code /api/me}.
 * Хеша пароля здесь нет.
 */
public record CurrentUser(UUID id, String name, String email, Role role) {

	public static CurrentUser of(User user) {
		return new CurrentUser(user.getId(), user.getName(), user.getEmail(), user.getRole());
	}

}
