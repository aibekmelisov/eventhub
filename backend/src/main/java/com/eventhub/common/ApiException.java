package com.eventhub.common;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;

/**
 * Ожидаемая ошибка API с кодом из раздела 5 («Коды ошибок»), например 409 {@code EMAIL_TAKEN}.
 * Сервис бросает её, а {@link ApiExceptionHandler} превращает в {@link ApiError}.
 */
public class ApiException extends RuntimeException {

	private final HttpStatus status;

	private final String code;

	private final transient Object details;

	public ApiException(HttpStatus status, String code, String message) {
		this(status, code, message, null);
	}

	public ApiException(HttpStatus status, String code, String message, Object details) {
		super(message);
		this.status = status;
		this.code = code;
		this.details = details;
	}

	/** 400 {@code VALIDATION_FAILED} с одним неверным полем — в том же виде, что ошибки Bean Validation. */
	public static ApiException invalidField(String field, String message) {
		return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some fields are invalid",
				Map.of("fields", List.of(new ApiExceptionHandler.InvalidField(field, message))));
	}

	public HttpStatus getStatus() {
		return status;
	}

	public String getCode() {
		return code;
	}

	public Object getDetails() {
		return details;
	}

}
