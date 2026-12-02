package com.eventhub.performances;

import java.util.UUID;

import com.eventhub.common.TimestampedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Зал (таблица {@code venues}). */
@Entity //класс связан с табл
@Table(name = "venues")
public class Venue extends TimestampedEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false)
	private String name;

	@Column(nullable = false)
	private String city;

	@Column(nullable = false)
	private String address;

	/** Часовой пояс зала, например {@code Asia/Bishkek}: в нём время показа выводится на экран. */
	@Column(nullable = false)
	private String timezone;

	protected Venue() {
	}

	public Venue(String name, String city, String address, String timezone) {
		this.name = name;
		this.city = city;
		this.address = address;
		this.timezone = timezone;
	}

	public UUID getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getCity() {
		return city;
	}

	public void setCity(String city) {
		this.city = city;
	}

	public String getAddress() {
		return address;
	}

	public void setAddress(String address) {
		this.address = address;
	}

	public String getTimezone() {
		return timezone;
	}

	public void setTimezone(String timezone) {
		this.timezone = timezone;
	}

}
