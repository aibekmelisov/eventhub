package com.eventhub.common;

import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;

/** Разбор ошибок базы, которые {@link EventHubSQLiteDialect} помечает видом нарушения. */
public final class DatabaseErrors {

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

}
