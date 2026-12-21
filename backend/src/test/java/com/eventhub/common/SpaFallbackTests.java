package com.eventhub.common;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.containsString;

import java.util.List;
import java.util.UUID;

import com.eventhub.auth.SessionCookies;
import com.eventhub.auth.SessionTokens;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

// Раздача интерфейса (раздел 7): адреса интерфейса получают index.html, а /api, /actuator и Swagger — JSON 404.
// index.html здесь свой, из src/test/resources/static: тест не зависит от того, собран ли интерфейс.
@SpringBootTest
@Import(PostgresTestConfig.class)
@AutoConfigureMockMvc
class SpaFallbackTests {

	private static final String TEST_INDEX = "spa-fallback-test-index";

	// Покупатель из data.sql: адреса /api закрыты для гостя (401), а здесь нужен именно ответ «не найдено».
	private static final UUID CUSTOMER = UUID.fromString("a0000000-0000-4000-8000-000000000003");

	@Autowired
	private MockMvc mvc;

	@Autowired
	private SessionTokens tokens;

	@Test
	void appRoutesGetIndexHtml() throws Exception {
		for (String path : List.of("/index.html", "/events", "/events/" + UUID.randomUUID(), "/bookings",
				"/bookings/ABCD2345", "/performances/" + UUID.randomUUID() + "/checkout", "/admin/venues")) {
			mvc.perform(get(path).accept(MediaType.TEXT_HTML))
					.andExpect(status().isOk())
					.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
					.andExpect(content().string(containsString(TEST_INDEX)));
		}
		// Корень обслуживает welcome page Spring Boot: внутренний forward на index.html (MockMvc его не выполняет).
		mvc.perform(get("/").accept(MediaType.TEXT_HTML))
				.andExpect(status().isOk())
				.andExpect(forwardedUrl("index.html"));
	}

	@Test
	void missingFileIs404NotIndexHtml() throws Exception {
		// Иначе браузер получил бы HTML вместо скрипта.
		mvc.perform(get("/assets/no-such-file.js"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void apiActuatorAndApiDocsAreJson404() throws Exception {
		Cookie customer = new Cookie(SessionCookies.NAME, tokens.issue(CUSTOMER));
		for (String path : List.of("/api/no-such-thing", "/api/events/" + UUID.randomUUID() + "/no-such-thing")) {
			mvc.perform(get(path).cookie(customer).accept(MediaType.TEXT_HTML, APPLICATION_JSON))
					.andExpect(status().isNotFound())
					.andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON))
					.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		}
		mvc.perform(get("/actuator/no-such-endpoint").accept(MediaType.TEXT_HTML, APPLICATION_JSON))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		// Вне профиля dev документация закрыта целиком: гостю 401, а не страница интерфейса.
		mvc.perform(get("/v3/api-docs/no-such-group"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
		// Health по-прежнему работает.
		mvc.perform(get("/actuator/health")).andExpect(status().isOk());
	}

}
