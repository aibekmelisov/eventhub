package com.eventhub.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Аутентификация и профиль (раздел 5): регистрация, вход, выход, {@code /api/me}. */
@RestController
@RequestMapping("/api")
public class AuthController {

	private final AuthService auth;

	private final SessionTokens tokens;

	private final SessionCookies cookies;

	public AuthController(AuthService auth, SessionTokens tokens, SessionCookies cookies) {
		this.auth = auth;
		this.tokens = tokens;
		this.cookies = cookies;
	}

	/** Регистрация покупателя; вход сразу после регистрации. */
	@PostMapping("/auth/register")
	public ResponseEntity<CurrentUser> register(@Valid @RequestBody RegisterRequest body) {
		CurrentUser user = auth.register(body.name(), body.email(), body.password());
		return ResponseEntity.status(HttpStatus.CREATED)
				.header(HttpHeaders.SET_COOKIE, sessionCookie(user))
				.body(user);
	}

	@PostMapping("/auth/login")
	public ResponseEntity<CurrentUser> login(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
		CurrentUser user = auth.login(body.email(), body.password(), request.getRemoteAddr());
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, sessionCookie(user))
				.body(user);
	}

	/** Сбрасывает cookie. Сам токен до конца срока не отзывается: принятый риск (раздел 12). */
	@PostMapping("/auth/logout")
	public ResponseEntity<Void> logout() {
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, cookies.cleared().toString())
				.build();
	}

	@GetMapping("/me")
	public CurrentUser me(@AuthenticationPrincipal CurrentUser user) {
		return user;
	}

	private String sessionCookie(CurrentUser user) {
		return cookies.session(tokens.issue(user.id())).toString();
	}

}
