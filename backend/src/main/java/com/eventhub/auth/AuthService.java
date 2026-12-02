package com.eventhub.auth;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

import com.eventhub.common.ApiException;
import com.eventhub.common.DatabaseErrors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Регистрация и вход (раздел 8).
 * <p>
 * Методы намеренно без {@code @Transactional}: BCrypt с cost 12 считается около 0,25 с, и держать всё это время
 * транзакцию IMMEDIATE (блокировку записи во всю базу) незачем. Каждый запрос к базе идёт в своей короткой транзакции.
 */
@Service
public class AuthService {

	/** BCrypt учитывает только первые 72 байта пароля, а на более длинном падает. */
	private static final int BCRYPT_MAX_BYTES = 72;

	private final UserRepository users;

	private final PasswordEncoder passwordEncoder;

	private final LoginRateLimiter rateLimiter;

	/** Хеш для проверки при неизвестном email: ответ идёт столько же времени, и по нему не понять, есть ли адрес. */
	private final String dummyHash;

	public AuthService(UserRepository users, PasswordEncoder passwordEncoder, LoginRateLimiter rateLimiter) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.rateLimiter = rateLimiter;
		this.dummyHash = passwordEncoder.encode("not-a-real-password");
	}

	/** Регистрирует покупателя. Email приводится к нижнему регистру; занятый email — 409 {@code EMAIL_TAKEN}. */
	public CurrentUser register(String name, String email, String password) {
		String normalizedEmail = normalizeEmail(email);
		if (users.existsByEmail(normalizedEmail)) {
			throw emailTaken();
		}
		User user = new User(name.trim(), normalizedEmail, passwordEncoder.encode(password), Role.CUSTOMER);
		try {
			users.saveAndFlush(user);
		}
		catch (DataIntegrityViolationException e) {
			// Два одновременных запроса с одним email: проверку выше прошли оба, но базу не обманешь.
			if (DatabaseErrors.isUniqueViolation(e)) {
				throw emailTaken();
			}
			throw e;
		}
		return CurrentUser.of(user);
	}

	/**
	 * Вход. Ошибка одинакова для неизвестного email и неверного пароля. После 10 попыток за 15 минут
	 * с одного IP на один email — 429 {@code RATE_LIMITED}, даже с верным паролем.
	 */
	public CurrentUser login(String email, String password, String clientIp) {
		String normalizedEmail = normalizeEmail(email);
		if (!rateLimiter.tryAttempt(clientIp, normalizedEmail)) {
			throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Too many login attempts. Try again later.");
		}
		Optional<User> user = users.findByEmail(normalizedEmail);
		boolean passwordFits = password.getBytes(StandardCharsets.UTF_8).length <= BCRYPT_MAX_BYTES;
		boolean matches = passwordFits
				&& passwordEncoder.matches(password, user.map(User::getPasswordHash).orElse(dummyHash));
		if (user.isEmpty() || !matches) {
			throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Invalid email or password");
		}
		return CurrentUser.of(user.get());
	}

	static String normalizeEmail(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}

	private static ApiException emailTaken() {
		return new ApiException(HttpStatus.CONFLICT, "EMAIL_TAKEN", "Email is already registered");
	}

}
