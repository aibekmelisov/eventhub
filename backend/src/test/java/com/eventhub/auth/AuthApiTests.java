package com.eventhub.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.UUID;

import com.eventhub.common.PostgresTestConfig;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

// Регистрация, вход и выход через HTTP (разделы 5 и 8).
// База и счётчик попыток входа — общие для всех тестов прогона,
// поэтому у каждого теста свой email: ни «email занят», ни лимит входа соседей не задевают.
@SpringBootTest
@Import(PostgresTestConfig.class)
@AutoConfigureMockMvc
class AuthApiTests {

	private static final String PASSWORD = "correct-horse-battery";

	@Autowired
	private MockMvc mvc;

	@Test
	void registrationCreatesCustomerAndSignsInRightAway() throws Exception {
		String email = uniqueEmail();

		MvcResult result = mvc.perform(registration("Anna Petrova", email.toUpperCase(Locale.ROOT), PASSWORD))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").isNotEmpty())
				.andExpect(jsonPath("$.name").value("Anna Petrova"))
				.andExpect(jsonPath("$.email").value(email)) // приведён к нижнему регистру
				.andExpect(jsonPath("$.role").value("CUSTOMER"))
				.andExpect(jsonPath("$.passwordHash").doesNotExist())
				.andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
						startsWith("eh_session="), containsString("Path=/"), containsString("Max-Age=43200"),
						containsString("HttpOnly"), containsString("SameSite=Lax"), not(containsString("Secure")))))
				.andReturn();

		// «Вход сразу после регистрации»: с выданной cookie /api/me отвечает профилем.
		mvc.perform(get("/api/me").cookie(sessionFrom(result)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.role").value("CUSTOMER"));
	}

	@Test
	void secondRegistrationWithSameEmailIs409() throws Exception {
		String email = uniqueEmail();
		register(email);

		mvc.perform(registration("Someone Else", email.toUpperCase(Locale.ROOT), PASSWORD))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EMAIL_TAKEN"))
				.andExpect(jsonPath("$.message").value("Email is already registered"))
				.andExpect(jsonPath("$.requestId").isNotEmpty())
				.andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
	}

	@Test
	void invalidRegistrationListsEveryBadField() throws Exception {
		mvc.perform(registration("A", "not-an-email", "short"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.details.fields[*].field", containsInAnyOrder("name", "email", "password")))
				// Интерфейс выводит этот текст под полем пароля, поэтому он свой, а не «between 8 and 2147483647».
				.andExpect(jsonPath("$.details.fields[?(@.field == 'password')].message",
						contains("must be at least 8 characters long")));

		// 37 кириллических букв — это 74 байта: по числу символов пароль проходит, но для BCrypt он длиннее 72 байт.
		mvc.perform(registration("Anna", uniqueEmail(), "я".repeat(37)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.details.fields[*].field", contains("password")))
				.andExpect(jsonPath("$.details.fields[0].message").value("must be at most 72 bytes long"));
	}

	@Test
	void loginReturnsProfileAndSessionCookie() throws Exception {
		String email = uniqueEmail();
		register(email);

		MvcResult result = mvc.perform(login(email, PASSWORD))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email))
				.andExpect(jsonPath("$.role").value("CUSTOMER"))
				.andExpect(header().string(HttpHeaders.SET_COOKIE, startsWith("eh_session=")))
				.andReturn();

		mvc.perform(get("/api/me").cookie(sessionFrom(result)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value(email));
	}

	@Test
	void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
		String email = uniqueEmail();
		register(email);

		mvc.perform(login(email, "wrong-password"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
				.andExpect(jsonPath("$.message").value("Invalid email or password"))
				.andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

		// Такого email нет — ответ тот же, чтобы по нему нельзя было узнать, кто зарегистрирован.
		mvc.perform(login(uniqueEmail(), "wrong-password"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
				.andExpect(jsonPath("$.message").value("Invalid email or password"));
	}

	@Test
	void logoutClearsSessionCookie() throws Exception {
		Cookie session = register(uniqueEmail());

		mvc.perform(post("/api/auth/logout").cookie(session))
				.andExpect(status().isNoContent())
				.andExpect(header().string(HttpHeaders.SET_COOKIE,
						allOf(startsWith("eh_session=;"), containsString("Max-Age=0"), containsString("Path=/"))));

		// Выход — только для вошедших.
		mvc.perform(post("/api/auth/logout"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
	}

	@Test
	void eleventhLoginAttemptWithin15MinutesGets429() throws Exception {
		String email = uniqueEmail();
		register(email);

		for (int attempt = 1; attempt <= LoginRateLimiter.MAX_ATTEMPTS; attempt++) {
			mvc.perform(login(email, "wrong-password")).andExpect(status().isUnauthorized());
		}
		// Одиннадцатая попытка отклоняется даже с верным паролем.
		mvc.perform(login(email, PASSWORD))
				.andExpect(status().isTooManyRequests())
				.andExpect(jsonPath("$.code").value("RATE_LIMITED"))
				.andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

		// Лимит на пару «IP и email»: другой email с того же IP входит как обычно.
		String otherEmail = uniqueEmail();
		register(otherEmail);
		mvc.perform(login(otherEmail, PASSWORD)).andExpect(status().isOk());
	}

	private static String uniqueEmail() {
		return "user-" + UUID.randomUUID() + "@example.com";
	}

	private Cookie register(String email) throws Exception {
		MvcResult result = mvc.perform(registration("Test User", email, PASSWORD))
				.andExpect(status().isCreated())
				.andReturn();
		return sessionFrom(result);
	}

	private static Cookie sessionFrom(MvcResult result) {
		Cookie cookie = result.getResponse().getCookie(SessionCookies.NAME);
		assertThat(cookie).as("cookie %s в ответе", SessionCookies.NAME).isNotNull();
		return new Cookie(cookie.getName(), cookie.getValue());
	}

	private static MockHttpServletRequestBuilder registration(String name, String email, String password) {
		return post("/api/auth/register").contentType(APPLICATION_JSON).content("""
				{"name": "%s", "email": "%s", "password": "%s"}""".formatted(name, email, password));
	}

	private static MockHttpServletRequestBuilder login(String email, String password) {
		return post("/api/auth/login").contentType(APPLICATION_JSON).content("""
				{"email": "%s", "password": "%s"}""".formatted(email, password));
	}

}
