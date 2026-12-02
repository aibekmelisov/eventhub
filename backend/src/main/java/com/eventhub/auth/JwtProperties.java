package com.eventhub.auth;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Секрет подписи JWT ({@code app.jwt.secret}). Задаётся переменной {@code APP_JWT_SECRET};
 * в профиле dev — из {@code application-dev.properties}, в тестах — из {@code src/test/resources/config}.
 */
@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(
		@NotBlank(message = "задайте переменную APP_JWT_SECRET или запустите приложение с профилем dev") String secret) {
}
