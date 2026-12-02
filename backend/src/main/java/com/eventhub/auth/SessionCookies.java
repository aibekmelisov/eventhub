package com.eventhub.auth;

import java.time.Duration;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** Cookie сессии {@code eh_session}: {@code HttpOnly}, {@code SameSite=Lax}, {@code Path=/} (раздел 8). */
@Component
public class SessionCookies {

	public static final String NAME = "eh_session";

	private final boolean secure;

	public SessionCookies(CookieProperties properties) {
		this.secure = properties.secure();
	}

	public ResponseCookie session(String token) {
		return base(token).maxAge(SessionTokens.LIFETIME).build();
	}

	/** Выход: браузер удаляет cookie с нулевым сроком жизни. */
	public ResponseCookie cleared() {
		return base("").maxAge(Duration.ZERO).build();
	}

	private ResponseCookie.ResponseCookieBuilder base(String value) {
		return ResponseCookie.from(NAME, value).httpOnly(true).secure(secure).sameSite("Lax").path("/");
	}

}
