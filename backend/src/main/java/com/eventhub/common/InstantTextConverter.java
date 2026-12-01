package com.eventhub.common;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

/**
 * Хранит {@link Instant} в SQLite текстом ISO-8601 в UTC с точностью до секунды: {@code 2026-12-05T12:00:00Z}.
 * <p>
 * Один формат без дробных секунд нужен, чтобы строки времени правильно сравнивались и сортировались
 * в SQL (поиск по {@code from} и {@code to}). Без конвертера драйвер SQLite записал бы время числом.
 * {@code autoApply} включает конвертер для всех полей типа {@code Instant}.
 */
@Converter(autoApply = true)
public class InstantTextConverter implements AttributeConverter<Instant, String> {

	@Override
	public String convertToDatabaseColumn(Instant value) {
		return value == null ? null : value.truncatedTo(ChronoUnit.SECONDS).toString();
	}

	@Override
	public Instant convertToEntityAttribute(String text) {
		return text == null ? null : Instant.parse(text);
	}

}
