package com.eventhub.common;

import com.eventhub.auth.AdminProperties;
import com.eventhub.auth.CookieProperties;
import com.eventhub.auth.JwtProperties;
import com.eventhub.auth.SessionAuthenticationFilter;
import com.eventhub.auth.SessionTokens;
import com.eventhub.auth.UserRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Безопасность по разделу 8: сессия в cookie с JWT, права по ролям, ошибки в общем JSON-формате.
 * {@code @EnableMethodSecurity} включает {@code @PreAuthorize} в сервисах.
 */
@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties({JwtProperties.class, CookieProperties.class, AdminProperties.class})
public class SecurityConfig {

	/** Адреса Swagger UI и описания API (springdoc). */
	private static final String[] API_DOCS = {"/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**"};

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, SessionTokens tokens, UserRepository users,
			@Qualifier("handlerExceptionResolver") HandlerExceptionResolver errors, Environment environment) throws Exception {
		// Документация API открыта только в профиле dev (раздел 3); иначе закрыта, даже если springdoc включат по ошибке.
		boolean apiDocsOpen = environment.matchesProfiles("dev");
		http
				// Сессия в своей cookie с JWT: серверная HTTP-сессия, форма входа и Basic не нужны.
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.formLogin(form -> form.disable())
				.httpBasic(basic -> basic.disable())
				.logout(logout -> logout.disable())
				// Встроенная CSRF-защита на токенах заменена cookie SameSite=Lax и проверкой Origin (раздел 8).
				.csrf(csrf -> csrf.disable())
				.addFilterBefore(new OriginCheckFilter(errors), CsrfFilter.class)
				.addFilterBefore(new SessionAuthenticationFilter(tokens, users), AnonymousAuthenticationFilter.class)
				// Ошибки самого Spring Security уходят в ApiExceptionHandler, как и ошибки контроллеров:
				// гость получает 401 UNAUTHENTICATED (по умолчанию было бы 403 без тела), чужая роль — 403 FORBIDDEN.
				.exceptionHandling(exceptions -> exceptions
						.authenticationEntryPoint((request, response, e) -> errors.resolveException(request, response, null, e))
						.accessDeniedHandler((request, response, e) -> errors.resolveException(request, response, null, e)))
				.authorizeHttpRequests(auth -> {
					if (apiDocsOpen) {
						auth.requestMatchers(API_DOCS).permitAll();
					}
					else {
						auth.requestMatchers(API_DOCS).denyAll();
					}
					auth
						.requestMatchers("/actuator/health", "/error").permitAll()
						.requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
						// Каталог и карта показа открыты гостям (раздел 5).
						.requestMatchers(HttpMethod.GET, "/api/events", "/api/events/*", "/api/cities",
								"/api/performances/*", "/api/performances/*/seats").permitAll()
						.requestMatchers("/api/bookings/**").hasRole("CUSTOMER")
						.requestMatchers("/api/organizer/**").hasRole("ORGANIZER")
						.requestMatchers("/api/admin/**").hasRole("ADMIN")
						.requestMatchers("/api/**").authenticated()
						// Всё остальное — файлы интерфейса и его адреса вроде /bookings (раздел 7), они открыты всем.
						.anyRequest().permitAll();
				});
		return http.build();
	}

	/** BCrypt с cost 12 (раздел 8). */
	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder(12);
	}

}
