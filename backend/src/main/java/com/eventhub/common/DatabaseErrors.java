package com.eventhub.common;

import java.sql.SQLException;

import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;
import org.hibernate.exception.LockAcquisitionException;
import org.springframework.dao.PessimisticLockingFailureException;

/** Разбор ошибок базы, которые {@link EventHubSQLiteDialect} помечает видом нарушения. */
public final class DatabaseErrors {

	/** Коды SQLite «база занята» и «таблица заблокирована»; драйвер отдаёт их в {@code SQLException.getErrorCode()}. */
	private static final int SQLITE_BUSY = 5;

	private static final int SQLITE_LOCKED = 6;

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

	/**
	 * База занята дольше {@code busy_timeout} (5 с): другая транзакция держит блокировку записи.
	 * Ошибка приходит по-разному — при открытии транзакции ({@code BEGIN IMMEDIATE}) или при записи, —
	 * поэтому ищем её по всей цепочке причин.
	 */
	public static boolean isBusy(Throwable error) {
		for (Throwable cause = error; cause != null; cause = cause.getCause()) {
			if (cause instanceof PessimisticLockingFailureException || cause instanceof LockAcquisitionException) {
				return true;
			}
			if (cause instanceof SQLException sqlException
					&& (sqlException.getErrorCode() == SQLITE_BUSY || sqlException.getErrorCode() == SQLITE_LOCKED)) {
				return true;
			}
		}
		return false;
	}

}
