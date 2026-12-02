package com.eventhub.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Защита от подбора пароля (раздел 8): не больше 10 попыток входа за 15 минут на пару «IP и email».
 * Счётчики в памяти приложения; для одного экземпляра этого достаточно.
 */
@Component
public class LoginRateLimiter {

	static final int MAX_ATTEMPTS = 10;

	static final Duration WINDOW = Duration.ofMinutes(15);

	/** Сколько разных пар хранить, прежде чем вычистить устаревшие. */
	private static final int CLEANUP_THRESHOLD = 10_000;

	private final Map<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();

	private final Clock clock;

	public LoginRateLimiter(Clock clock) {
		this.clock = clock;
	}

	/** Записывает попытку и отвечает, разрешена ли она. Отклонённая попытка не продлевает блокировку. */
	public boolean tryAttempt(String clientIp, String email) {
		Instant now = clock.instant();
		Instant windowStart = now.minus(WINDOW);
		if (attempts.size() > CLEANUP_THRESHOLD) {
			removeExpired(windowStart);
		}
		boolean[] allowed = {false};
		attempts.compute(clientIp + " " + email, (key, times) -> {
			Deque<Instant> recent = times != null ? times : new ArrayDeque<>();
			dropOlderThan(recent, windowStart);
			if (recent.size() < MAX_ATTEMPTS) {
				recent.addLast(now);
				allowed[0] = true;
			}
			return recent;
		});
		return allowed[0];
	}

	private void removeExpired(Instant windowStart) {
		for (String key : attempts.keySet()) {
			attempts.computeIfPresent(key, (k, times) -> {
				dropOlderThan(times, windowStart);
				return times.isEmpty() ? null : times;
			});
		}
	}

	private static void dropOlderThan(Deque<Instant> times, Instant windowStart) {
		while (!times.isEmpty() && !times.peekFirst().isAfter(windowStart)) {
			times.pollFirst();
		}
	}

}
