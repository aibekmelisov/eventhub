package com.eventhub.common;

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
