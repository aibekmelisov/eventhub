package com.eventhub.common;

import java.sql.SQLException;
import java.util.Set;

import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;

/** Разбор ошибок PostgreSQL: что нарушено и можно ли просто повторить запрос. */
public final class DatabaseErrors {

	/**
	 * Коды SQLState, при которых запрос можно повторить: {@code 55P03} — строка заблокирована дольше {@code lock_timeout}
	 * (5 с, см. application.properties), {@code 40P01} — взаимная блокировка, {@code 40001} — конфликт сериализации.
	 */
	private static final Set<String> RETRYABLE = Set.of("55P03", "40P01", "40001");

	private DatabaseErrors() {
	}

	/** Нарушен уникальный индекс или ключ: например, email уже занят или место уже продано. */
	public static boolean isUniqueViolation(Throwable error) {
		for (Throwable cause = error; cause != null; cause = cause.getCause()) {
			if (cause instanceof ConstraintViolationException violation) {
				return violation.getKind() == ConstraintKind.UNIQUE;
			}
		}
		return false;
	}

	/** Нужную строку держит другая транзакция. Ищем по всей цепочке причин: Hibernate и Spring оборачивают ошибку драйвера. */
	public static boolean isBusy(Throwable error) {
		for (Throwable cause = error; cause != null; cause = cause.getCause()) {
			if (cause instanceof SQLException sqlException && sqlException.getSQLState() != null
					&& RETRYABLE.contains(sqlException.getSQLState())) {
				return true;
			}
		}
		return false;
	}

}
