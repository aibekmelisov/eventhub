package com.eventhub.common;

import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Единый формат ошибок (раздел 5). Сюда приходят исключения из контроллеров и сервисов,
 * а также ошибки самого Spring Security: {@link SecurityConfig} передаёт их через {@code handlerExceptionResolver}.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	/** Поле запроса, не прошедшее проверку; список таких полей лежит в {@code details.fields}. */
	public record InvalidField(String field, String message) {
	}

	@ExceptionHandler(ApiException.class)
	ResponseEntity<ApiError> handleApiException(ApiException e, HttpServletRequest request) {
		return error(e.getStatus(), e.getCode(), e.getMessage(), e.getDetails(), request);
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ApiError> handleInvalidBody(MethodArgumentNotValidException e, HttpServletRequest request) {
		List<InvalidField> fields = e.getBindingResult().getFieldErrors().stream()
				.map(fieldError -> new InvalidField(fieldError.getField(), fieldError.getDefaultMessage()))
				.toList();
		return error(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some fields are invalid",
				Map.of("fields", fields), request);
	}

	/** Параметр запроса не прошёл проверку, например {@code limit=500} при максимуме 100. */
	@ExceptionHandler(HandlerMethodValidationException.class)
	ResponseEntity<ApiError> handleInvalidParameters(HandlerMethodValidationException e, HttpServletRequest request) {
		List<InvalidField> fields = e.getParameterValidationResults().stream()
				.flatMap(result -> result.getResolvableErrors().stream()
						.map(error -> new InvalidField(result.getMethodParameter().getParameterName(), error.getDefaultMessage())))
				.toList();
		return error(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some fields are invalid", Map.of("fields", fields), request);
	}

	/** Значение не того типа: {@code category=FOO}, дата не в ISO 8601, id не UUID. Иначе это ушло бы в 500. */
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	ResponseEntity<ApiError> handleTypeMismatch(MethodArgumentTypeMismatchException e, HttpServletRequest request) {
		return error(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Some fields are invalid",
				Map.of("fields", List.of(new InvalidField(e.getName(), "has an invalid value"))), request);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<ApiError> handleUnreadableBody(HttpMessageNotReadableException e, HttpServletRequest request) {
		return error(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Request body is missing or malformed", null, request);
	}

	/** Нет сессии или она недействительна. Без этого Spring Security ответил бы 403 без тела. */
	@ExceptionHandler(AuthenticationException.class)
	ResponseEntity<ApiError> handleUnauthenticated(AuthenticationException e, HttpServletRequest request) {
		return unauthenticated(request);
	}

	@ExceptionHandler(AccessDeniedException.class)
	ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException e, HttpServletRequest request) {
		// @PreAuthorize в сервисе бросает это исключение и гостю, а гостю нужен 401, а не 403.
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || authentication instanceof AnonymousAuthenticationToken) {
			return unauthenticated(request);
		}
		return error(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not have access to this action", null, request);
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<ApiError> handleOther(Exception e, HttpServletRequest request) {
		// Ошибки Spring MVC со своим статусом: нет такого адреса (404), не тот метод (405) и т. п.
		if (e instanceof ErrorResponse springError) {
			HttpStatus status = HttpStatus.resolve(springError.getStatusCode().value());
			if (status != null && status.is4xxClientError()) {
				return error(status, codeFor(status), status.getReasonPhrase(), null, request);
			}
		}
		// Строка заблокирована дольше lock_timeout (5 с): запрос можно просто повторить. Это не сбой сервера, поэтому не 500.
		if (DatabaseErrors.isBusy(e)) {
			log.warn("Database busy, requestId={}: {}", RequestIdFilter.of(request), e.getMessage());
			return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
					.header(HttpHeaders.RETRY_AFTER, "1")
					.body(new ApiError("SERVER_BUSY", "The server is busy. Please try again.", null, RequestIdFilter.of(request)));
		}
		// Непредвиденная ошибка: стек только в логе, клиенту — только requestId (раздел 8).
		log.error("Unexpected error, requestId={}", RequestIdFilter.of(request), e);
		return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL", "Unexpected error", null, request);
	}

	private static ResponseEntity<ApiError> unauthenticated(HttpServletRequest request) {
		return error(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Authentication required", null, request);
	}

	private static String codeFor(HttpStatus status) {
		return switch (status) {
			case BAD_REQUEST -> "VALIDATION_FAILED";
			case UNAUTHORIZED -> "UNAUTHENTICATED";
			case FORBIDDEN -> "FORBIDDEN";
			case NOT_FOUND -> "NOT_FOUND";
			default -> status.name();
		};
	}

	private static ResponseEntity<ApiError> error(HttpStatus status, String code, String message, Object details,
			HttpServletRequest request) {
		return ResponseEntity.status(status).body(new ApiError(code, message, details, RequestIdFilter.of(request)));
	}

}
