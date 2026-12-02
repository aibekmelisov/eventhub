package com.eventhub.auth;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

import javax.crypto.SecretKey;

import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

/**
 * JWT сессии (раздел 8): HS256, поля {@code sub} (id пользователя) и {@code exp}, срок жизни 12 часов.
 * Роли в токене нет: фильтр каждый раз читает пользователя из базы.
 */
@Component
public class SessionTokens {

	public static final Duration LIFETIME = Duration.ofHours(12);

	/** HS256 требует ключ не короче 256 бит. */
	private static final int MIN_SECRET_BYTES = 32;

	private final SecretKey key;

	private final Clock clock;

	public SessionTokens(JwtProperties properties, Clock clock) {
		byte[] secret = properties.secret().getBytes(StandardCharsets.UTF_8);
		if (secret.length < MIN_SECRET_BYTES) {
			throw new IllegalStateException("app.jwt.secret (APP_JWT_SECRET) must be at least 32 bytes long");
		}
		this.key = Keys.hmacShaKeyFor(secret);
		this.clock = clock;
	}

	public String issue(UUID userId) {
		Instant now = clock.instant();
		return Jwts.builder()
				.subject(userId.toString())
				.expiration(Date.from(now.plus(LIFETIME)))
				.signWith(key, Jwts.SIG.HS256)
				.compact();
	}

	/** id пользователя из действующего токена; пусто, если токен подделан, испорчен или истёк. */
	public Optional<UUID> verify(String token) {
		try {
			String subject = Jwts.parser()
					.verifyWith(key)
					.clock(() -> Date.from(clock.instant()))
					.build()
					.parseSignedClaims(token)
					.getPayload()
					.getSubject();
			return Optional.ofNullable(subject).map(UUID::fromString);
		}
		catch (JwtException | IllegalArgumentException e) {
			return Optional.empty();
		}
	}

}
