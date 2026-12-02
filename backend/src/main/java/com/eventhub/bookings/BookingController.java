package com.eventhub.bookings;

import java.net.URI;
import java.util.List;
import java.util.Map;

import com.eventhub.auth.CurrentUser;
import com.eventhub.common.ApiException;
import com.eventhub.common.ApiExceptionHandler.InvalidField;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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
			throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some fields are invalid",
					Map.of("fields", List.of(new InvalidField("seatIds", "must not contain duplicates"))));
		}
		BookingResponse booking = service.book(customer.id(), body.performanceId(), body.seatIds());
		return ResponseEntity.created(URI.create("/api/bookings/" + booking.reference())).body(booking);
	}

}
