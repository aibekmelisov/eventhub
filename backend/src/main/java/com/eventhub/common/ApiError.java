package com.eventhub.common;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Тело любой ошибки API (раздел 5, «Формат ошибки»):
 * {@code {"code": "...", "message": "...", "details": {...}, "requestId": "..."}}. Пустые поля не выводятся.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(String code, String message, Object details, String requestId) {
}
