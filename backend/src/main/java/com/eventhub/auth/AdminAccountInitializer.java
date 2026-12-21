package com.eventhub.auth;

import java.nio.charset.StandardCharsets;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Создаёт первого администратора из переменной {@code APP_ADMIN_PASSWORD}: в миграциях боевого профиля аккаунтов нет.
 * <p>
 * Если администратор уже есть, не делает ничего: смена переменной не меняет пароль, а после первого запуска её можно убрать.
 * В профиле dev и в тестах администратора создаёт {@code db/dev/R__demo_data.sql}, и переменная не нужна.
 * Работает после миграций, но до приёма запросов: при ошибке приложение не стартует.
 */
@Component
class AdminAccountInitializer implements SmartInitializingSingleton {

	private static final Logger log = LoggerFactory.getLogger(AdminAccountInitializer.class);

	private static final int MIN_LENGTH = 12;

	/** BCrypt учитывает только первые 72 байта. */
	private static final int MAX_BYTES = 72;

	private final UserRepository users;

	private final PasswordEncoder passwordEncoder;

	private final AdminProperties properties;

	AdminAccountInitializer(UserRepository users, PasswordEncoder passwordEncoder, AdminProperties properties) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.properties = properties;
	}

	@Override
	public void afterSingletonsInstantiated() {
		if (users.existsByRole(Role.ADMIN)) {
			return;
		}
		String password = properties.password();
		if (password == null || password.isBlank()) {
			throw new IllegalStateException("В базе нет администратора: задайте переменную APP_ADMIN_PASSWORD");
		}
		if (password.length() < MIN_LENGTH || password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
			throw new IllegalStateException("APP_ADMIN_PASSWORD: нужно не меньше " + MIN_LENGTH + " символов и не больше "
					+ MAX_BYTES + " байт");
		}
		users.save(new User("Administrator", AuthService.normalizeEmail(properties.email()),
				passwordEncoder.encode(password), Role.ADMIN));
		log.info("Создан первый администратор из APP_ADMIN_PASSWORD");
	}

}
