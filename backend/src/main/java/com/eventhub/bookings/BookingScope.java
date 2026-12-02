package com.eventhub.bookings;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Вкладки «Мои бронирования» ({@code GET /api/bookings?scope=…}, раздел 5):
 * upcoming — подтверждённые, показ ещё не начался; past — подтверждённые, показ уже начался; cancelled — отменённые.
 */
public enum BookingScope {

	UPCOMING, PAST, CANCELLED;

	/** Значение параметра в API: {@code upcoming}, {@code past}, {@code cancelled}. */
	public String apiName() {
		return name().toLowerCase(Locale.ROOT);
	}

	public static Optional<BookingScope> fromApiName(String value) {
		return Arrays.stream(values()).filter(scope -> scope.apiName().equals(value)).findFirst();
	}

	public static String allowedValues() {
		return Arrays.stream(values()).map(BookingScope::apiName).collect(Collectors.joining(", "));
	}

}
