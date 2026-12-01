package com.eventhub.common;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

/**
 * Общие поля {@code created_at} и {@code updated_at}, которые есть во всех таблицах.
 * Заполняются автоматически при сохранении; время с точностью до секунды, как в начальных данных.
 */
@MappedSuperclass
public abstract class TimestampedEntity {

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@PrePersist
	protected void onCreate() {
		Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
		createdAt = now;
		updatedAt = now;
	}

	@PreUpdate
	protected void onUpdate() {
		updatedAt = Instant.now().truncatedTo(ChronoUnit.SECONDS);
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
