package com.eventhub.catalog;

import java.util.UUID;

import com.eventhub.auth.User;
import com.eventhub.common.TimestampedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** Событие организатора (таблица {@code events}). Новое событие создаётся неопубликованным. */
@Entity
@Table(name = "events")
public class Event extends TimestampedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "organizer_id", nullable = false)
	private User organizer;

	@Column(nullable = false)
	private String title;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private EventCategory category;

	private String description;

	@Column(name = "image_url")
	private String imageUrl;

	/** В базе INTEGER 0 или 1. */
	@Column(name = "is_published", nullable = false)
	private boolean published;

	/** В базе INTEGER 0 или 1. */
	@Column(name = "hidden_by_admin", nullable = false)
	private boolean hiddenByAdmin;

	protected Event() {
	}

	public Event(User organizer, String title, EventCategory category) {
		this.organizer = organizer;
		this.title = title;
		this.category = category;
	}

	public UUID getId() {
		return id;
	}

	public User getOrganizer() {
		return organizer;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public EventCategory getCategory() {
		return category;
	}

	public void setCategory(EventCategory category) {
		this.category = category;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public String getImageUrl() {
		return imageUrl;
	}

	public void setImageUrl(String imageUrl) {
		this.imageUrl = imageUrl;
	}

	public boolean isPublished() {
		return published;
	}

	public void setPublished(boolean published) {
		this.published = published;
	}

	public boolean isHiddenByAdmin() {
		return hiddenByAdmin;
	}

	public void setHiddenByAdmin(boolean hiddenByAdmin) {
		this.hiddenByAdmin = hiddenByAdmin;
	}

	/** Видно ли событие покупателям: опубликовано и не скрыто администратором (раздел 6). */
	public boolean isVisibleInCatalog() {
		return published && !hiddenByAdmin;
	}

}
