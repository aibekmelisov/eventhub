package com.eventhub.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import com.eventhub.auth.JwtProperties;
import com.eventhub.auth.SessionCookies;
import com.eventhub.auth.SessionTokens;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

// Ошибки самого Spring Security приходят в общем JSON-формате (раздел 5), права по ролям (раздел 8).
// Сессии здесь выдаются напрямую через SessionTokens, без /api/auth/login, поэтому лимит попыток входа не расходуется.
@SpringBootTest
@Import(PostgresTestConfig.class)
@AutoConfigureMockMvc
class ApiSecurityTests {

	// id из начальных данных (V2__seed.sql и db/dev)
	private static final UUID ADMIN = UUID.fromString("a0000000-0000-4000-8000-000000000001");
	private static final UUID CUSTOMER = UUID.fromString("a0000000-0000-4000-8000-000000000003");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private SessionTokens tokens;

	@Autowired
	private JwtProperties jwtProperties;

	@Test
	void meWithoutSessionIs401InOurFormatNot403() throws Exception {
		MvcResult result = mvc.perform(get("/api/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
				.andExpect(jsonPath("$.message").value("Authentication required"))
				.andReturn();

		// requestId в теле совпадает с заголовком X-Request-Id.
		String requestId = result.getResponse().getHeader(RequestIdFilter.HEADER);
		assertThat(requestId).isNotBlank();
		assertThat(result.getResponse().getContentAsString()).contains("\"requestId\":\"" + requestId + "\"");
	}

	@Test
	void brokenForgedOrExpiredSessionIsTreatedAsGuest() throws Exception {
		String expired = new SessionTokens(jwtProperties,
				Clock.fixed(Instant.now().minus(Duration.ofHours(13)), ZoneOffset.UTC)).issue(CUSTOMER);
		String signedWithAnotherSecret = new SessionTokens(
				new JwtProperties("another-secret-that-is-at-least-32-bytes"), Clock.systemUTC()).issue(CUSTOMER);

		for (String token : List.of("not-a-jwt", expired, signedWithAnotherSecret)) {
			mvc.perform(get("/api/me").cookie(new Cookie(SessionCookies.NAME, token)))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		}
		// Для сравнения: действующий токен того же пользователя принимается.
		mvc.perform(get("/api/me").cookie(sessionFor(CUSTOMER)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("customer@example.com"));
	}

	@Test
	void wrongRoleIs403AndGuestIs401() throws Exception {
		mvc.perform(get("/api/admin/users").cookie(sessionFor(CUSTOMER)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"))
				.andExpect(jsonPath("$.requestId").isNotEmpty());

		mvc.perform(get("/api/admin/users"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

		// Администратор проходит проверку роли.
		mvc.perform(get("/api/admin/users").cookie(sessionFor(ADMIN))).andExpect(status().isOk());

		// Несуществующий адрес за проверкой роли — 404, тоже в нашем формате.
		mvc.perform(get("/api/admin/no-such-page").cookie(sessionFor(ADMIN)))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void catalogIsOpenToGuests() throws Exception {
		mvc.perform(get("/api/events")).andExpect(status().isOk());
		mvc.perform(get("/api/cities")).andExpect(status().isOk());
	}

	@Test
	void apiDocsAreClosedOutsideDevProfile() throws Exception {
		// Эти тесты идут без профиля dev, как демо-сервер: документация закрыта даже для вошедших.
		for (String path : List.of("/v3/api-docs", "/swagger-ui.html", "/swagger-ui/index.html")) {
			mvc.perform(get(path))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
			mvc.perform(get(path).cookie(sessionFor(ADMIN)))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.code").value("FORBIDDEN"));
		}
	}

	@Test
	void crossSiteChangeIsRejected() throws Exception {
		String body = """
				{"email": "%s", "password": "whatever-password"}""".formatted("user-" + UUID.randomUUID() + "@example.com");

		mvc.perform(post("/api/auth/login").header(HttpHeaders.ORIGIN, "http://evil.example")
						.contentType(APPLICATION_JSON).content(body))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("FORBIDDEN"));

		// Со своего адреса запрос проходит дальше — до проверки пароля.
		mvc.perform(post("/api/auth/login").header(HttpHeaders.ORIGIN, "http://localhost")
						.contentType(APPLICATION_JSON).content(body))
				.andExpect(status().isUnauthorized());
	}

	private Cookie sessionFor(UUID userId) {
		return new Cookie(SessionCookies.NAME, tokens.issue(userId));
	}

}
