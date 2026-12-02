package com.eventhub.common;

import java.sql.SQLException;

import org.hibernate.boot.model.FunctionContributions;
import org.hibernate.community.dialect.SQLiteDialect;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;
import org.hibernate.exception.spi.SQLExceptionConversionDelegate;
import org.hibernate.type.StandardBasicTypes;

/**
 * Диалект SQLite из {@code hibernate-community-dialects}: распознаёт нарушения ограничений базы
 * и знает функцию {@code casefold} для поиска без учёта регистра на любом алфавите.
 * <p>
 * Стандартный диалект (версия 7.4) не знает код ошибки {@code SQLITE_CONSTRAINT} (19). Без этого класса
 * нарушение уникального индекса или внешнего ключа превращается в общую ошибку JDBC, а в Spring — в
 * {@code JpaSystemException}, и сервис не может отличить «место уже продано» от любой другой ошибки.
 * С этим классом Spring выдаёт {@code DataIntegrityViolationException}, а вид нарушения (UNIQUE, FOREIGN_KEY и другие)
 * лежит в причине: {@link ConstraintViolationException#getKind()}. Так сервис бронирования отличит занятое место (UNIQUE).
 */
public class EventHubSQLiteDialect extends SQLiteDialect {

	/** Код SQLite для любого нарушения ограничения; драйвер sqlite-jdbc отдаёт его в {@code SQLException.getErrorCode()}. */
	private static final int SQLITE_CONSTRAINT = 19;

	/** Делает SQL-функцию {@code casefold(x)} из {@link SqliteConfig} доступной в JPQL как {@code casefold(...)}. */
	@Override
	public void initializeFunctionRegistry(FunctionContributions functionContributions) {
		super.initializeFunctionRegistry(functionContributions);
		functionContributions.getFunctionRegistry().registerPattern(SqliteConfig.CASEFOLD, SqliteConfig.CASEFOLD + "(?1)",
				functionContributions.getTypeConfiguration().getBasicTypeRegistry().resolve(StandardBasicTypes.STRING));
	}

	@Override
	public SQLExceptionConversionDelegate buildSQLExceptionConversionDelegate() {
		SQLExceptionConversionDelegate standard = super.buildSQLExceptionConversionDelegate();
		return (sqlException, message, sql) -> {
			if (sqlException.getErrorCode() == SQLITE_CONSTRAINT) {
				return new ConstraintViolationException(message, sqlException, sql, kindOf(sqlException), null);
			}
			return standard.convert(sqlException, message, sql);
		};
	}

	/** Вид ограничения по тексту ошибки SQLite, например «UNIQUE constraint failed: tickets.performance_id, tickets.seat_id». */
	private static ConstraintKind kindOf(SQLException sqlException) {
		String text = String.valueOf(sqlException.getMessage());
		if (text.contains("UNIQUE constraint failed")) {
			return ConstraintKind.UNIQUE;
		}
		if (text.contains("FOREIGN KEY constraint failed")) {
			return ConstraintKind.FOREIGN_KEY;
		}
		if (text.contains("NOT NULL constraint failed")) {
			return ConstraintKind.NOT_NULL;
		}
		if (text.contains("CHECK constraint failed")) {
			return ConstraintKind.CHECK;
		}
		return ConstraintKind.OTHER;
	}

}
