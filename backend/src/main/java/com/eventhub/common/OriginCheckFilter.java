package com.eventhub.common;

import java.io.IOException;
import java.util.Set;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Замена встроенной CSRF-защиты (раздел 8): изменяющий запрос с чужим заголовком {@code Origin} получает 403.
 * Браузер ставит {@code Origin} на POST/PUT/PATCH/DELETE с другого сайта; запросы без него (curl, тесты) пропускаются.
 * Вместе с cookie {@code SameSite=Lax} это не даёт чужому сайту действовать от имени вошедшего пользователя.
 */
public class OriginCheckFilter extends OncePerRequestFilter {

	private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

	private final HandlerExceptionResolver errors;

	public OriginCheckFilter(HandlerExceptionResolver errors) {
		this.errors = errors;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String origin = request.getHeader(HttpHeaders.ORIGIN);
		if (origin != null && !SAFE_METHODS.contains(request.getMethod()) && !origin.equalsIgnoreCase(ownOrigin(request))) {
			errors.resolveException(request, response, null,
					new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Cross-site request rejected"));
			return;
		}
		chain.doFilter(request, response);
	}

	/** Адрес самого сервера, как его видит браузер: {@code http://localhost:8080}. */
	private static String ownOrigin(HttpServletRequest request) {
		String scheme = request.getScheme();
		int port = request.getServerPort();
		boolean defaultPort = ("http".equals(scheme) && port == 80) || ("https".equals(scheme) && port == 443);
		return scheme + "://" + request.getServerName() + (defaultPort ? "" : ":" + port);
	}

}
