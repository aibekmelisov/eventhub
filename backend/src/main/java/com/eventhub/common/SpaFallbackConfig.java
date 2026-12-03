package com.eventhub.common;

import java.io.IOException;
import java.util.List;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/**
 * Интерфейс из папки static (раздел 7): файлы сборки отдаются как есть, а адреса интерфейса вроде
 * {@code /bookings} или {@code /events/123} получают {@code index.html} — дальше маршрут выбирает React Router.
 *
 * <p>Шаблон {@code /**}{@code /{path}} в Spring 6+ не работает (PathPatternParser не пускает {@code **} в середину),
 * поэтому подмена сделана в резолвере статики. Стандартная раздача статики Spring Boot выключена
 * ({@code spring.web.resources.add-mappings=false}), чтобы этот обработчик {@code /**} был единственным.
 */
@Configuration
public class SpaFallbackConfig implements WebMvcConfigurer {

	/** Адреса не интерфейса: для них несуществующий путь — JSON 404 из ApiExceptionHandler, а не index.html. */
	private static final List<String> NOT_APP_PREFIXES = List.of("api", "actuator", "swagger-ui", "v3/api-docs");

	@Override
	public void addResourceHandlers(ResourceHandlerRegistry registry) {
		registry.addResourceHandler("/**")
				.addResourceLocations("classpath:/static/")
				.resourceChain(false)
				.addResolver(new SpaResourceResolver());
	}

	static boolean isAppRoute(String path) {
		for (String prefix : NOT_APP_PREFIXES) {
			if (path.equals(prefix) || path.startsWith(prefix + "/") || path.startsWith(prefix + ".")) {
				return false;
			}
		}
		// Путь с расширением — это файл (/assets/app.js, /favicon.svg). Если его нет, нужен 404, а не index.html:
		// иначе браузер получил бы HTML вместо скрипта.
		String lastSegment = path.substring(path.lastIndexOf('/') + 1);
		return !lastSegment.contains(".");
	}

	private static final class SpaResourceResolver extends PathResourceResolver {

		@Override
		protected Resource getResource(String resourcePath, Resource location) throws IOException {
			Resource file = super.getResource(resourcePath, location);
			if (file != null) {
				return file;
			}
			return isAppRoute(resourcePath) ? super.getResource("index.html", location) : null;
		}

	}

}
