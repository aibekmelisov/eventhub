package com.eventhub.auth;

import java.io.IOException;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

/**
 * Узнаёт пользователя по cookie {@code eh_session}: проверяет JWT и загружает пользователя из базы по {@code sub}.
 * Поэтому смена роли действует сразу, а удалённый пользователь теряет доступ (раздел 8).
 * Если cookie нет или токен недействителен, запрос идёт дальше как гостевой.
 */
public class SessionAuthenticationFilter extends OncePerRequestFilter {

	private final SessionTokens tokens;

	private final UserRepository users;

	public SessionAuthenticationFilter(SessionTokens tokens, UserRepository users) {
		this.tokens = tokens;
		this.users = users;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Cookie cookie = WebUtils.getCookie(request, SessionCookies.NAME);
		if (cookie != null && !cookie.getValue().isEmpty()) {
			tokens.verify(cookie.getValue()).flatMap(users::findForSession).ifPresent(user -> {
				var authentication = UsernamePasswordAuthenticationToken.authenticated(CurrentUser.of(user), null,
						List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
				SecurityContext context = SecurityContextHolder.createEmptyContext();
				context.setAuthentication(authentication);
				SecurityContextHolder.setContext(context);
			});
		}
		chain.doFilter(request, response);
	}

}
