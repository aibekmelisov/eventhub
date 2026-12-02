package com.eventhub.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Тело регистрации; правила из раздела 8. */
public record RegisterRequest(
		@NotBlank @Size(min = 2, max = 80) String name,
		@NotBlank @Email @Size(max = 254) String email,
		// Свой текст: стандартный был бы «size must be between 8 and 2147483647», а его интерфейс показывает под полем.
		@NotNull @Size(min = 8, message = "must be at least 8 characters long") @MaxUtf8Bytes(72) String password) {
}
