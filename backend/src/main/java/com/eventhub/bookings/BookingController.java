package com.eventhub.bookings;

import java.net.URI;
import java.util.List;
import java.util.Map;

import com.eventhub.auth.CurrentUser;
import com.eventhub.common.ApiException;
import com.eventhub.common.ApiExceptionHandler.InvalidField;
import com.eventhub.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Бронирования покупателя (раздел 5). Доступ только с ролью CUSTOMER — правило в {@code SecurityConfig}. */
@RestController
@RequestMapping("/api/bookings")
public class BookingController {

	private final BookingService service;

	public BookingController(BookingService service) {
		this.service = service;
	}

	@PostMapping
	public ResponseEntity<BookingResponse> book(@AuthenticationPrincipal CurrentUser customer,
			@Valid @RequestBody BookingRequest body) {
		if (body.hasDuplicateSeats()) {
			throw invalid("seatIds", "must not contain duplicates");
		}
		BookingResponse booking = service.book(customer.id(), body.performanceId(), body.seatIds());
		return ResponseEntity.created(URI.create("/api/bookings/" + booking.reference())).body(booking);
	}

	/** «Мои бронирования»: {@code scope} — upcoming (по умолчанию), past или cancelled. */
	@GetMapping
	public PageResponse<BookingSummary> list(@AuthenticationPrincipal CurrentUser customer,
			@RequestParam(defaultValue = "upcoming") String scope,
			@RequestParam(defaultValue = "1") @Min(1) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
		BookingScope bookingScope = BookingScope.fromApiName(scope)
				.orElseThrow(() -> invalid("scope", "must be one of: " + BookingScope.allowedValues()));
		return service.list(customer.id(), bookingScope, page, limit);
	}

	@GetMapping("/{reference}")
	public BookingResponse booking(@AuthenticationPrincipal CurrentUser customer, @PathVariable String reference) {
		return service.get(customer.id(), reference);
	}

	/** Отмена всей брони до начала показа; повторная отмена — тоже 200. */
	@PostMapping("/{reference}/cancel")
	public BookingResponse cancel(@AuthenticationPrincipal CurrentUser customer, @PathVariable String reference) {
		return service.cancel(customer.id(), reference);
	}

	private static ApiException invalid(String field, String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some fields are invalid",
				Map.of("fields", List.of(new InvalidField(field, message))));
	}

}
