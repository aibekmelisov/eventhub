package com.eventhub.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Флаг {@code Secure} у cookie сессии ({@code app.cookie.secure}, переменная {@code APP_COOKIE_SECURE}). */
@ConfigurationProperties("app.cookie")
public record CookieProperties(boolean secure) {
}
