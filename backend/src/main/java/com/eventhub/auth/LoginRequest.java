package com.eventhub.auth;

import jakarta.validation.constraints.NotBlank;

/** Тело входа. Длину и формат здесь не проверяем: на любую неудачу ответ один — «Invalid email or password». */
public record LoginRequest(@NotBlank String email, @NotBlank String password) {
}
