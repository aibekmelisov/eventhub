package com.eventhub.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Первый администратор: {@code app.admin.email} (APP_ADMIN_EMAIL) и {@code app.admin.password} (APP_ADMIN_PASSWORD).
 * У пароля нет значения по умолчанию.
 */
@ConfigurationProperties("app.admin")
public record AdminProperties(String email, String password) {

	/** Без пароля: чтобы он не попал в лог, если объект напечатают. */
	@Override
	public String toString() {
		return "AdminProperties[email=" + email + "]";
	}

}
