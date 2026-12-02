package com.eventhub.admin;

import java.util.UUID;

import com.eventhub.auth.Role;
import com.eventhub.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Кабинет администратора (раздел 5). Доступ только с ролью ADMIN — правило в {@code SecurityConfig}. */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

	private final AdminVenueService venues;

	private final AdminService admin;

	public AdminController(AdminVenueService venues, AdminService admin) {
		this.venues = venues;
		this.admin = admin;
	}

	@GetMapping("/venues")
	public PageResponse<AdminVenueView> venues(@RequestParam(defaultValue = "1") @Min(1) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
		return venues.venues(page, limit);
	}

	@PostMapping("/venues")
	public ResponseEntity<AdminVenueView> createVenue(@Valid @RequestBody VenueRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(venues.createVenue(body));
	}

	@PatchMapping("/venues/{id}")
	public AdminVenueView updateVenue(@PathVariable UUID id, @Valid @RequestBody VenuePatch body) {
		return venues.updateVenue(id, body);
	}

	@DeleteMapping("/venues/{id}")
	public ResponseEntity<Void> deleteVenue(@PathVariable UUID id) {
		venues.deleteVenue(id);
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/venues/{id}/zones")
	public ResponseEntity<AdminVenueView> addZone(@PathVariable UUID id, @Valid @RequestBody ZoneRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(venues.addZone(id, body));
	}

	@PostMapping("/zones/{id}/seats")
	public ResponseEntity<AdminVenueView> addSeats(@PathVariable UUID id, @Valid @RequestBody SeatsRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(venues.addSeats(id, body));
	}

	@DeleteMapping("/seats/{id}")
	public ResponseEntity<Void> deleteSeat(@PathVariable UUID id) {
		venues.deleteSeat(id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/events")
	public PageResponse<AdminEventView> events(@RequestParam(defaultValue = "1") @Min(1) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
		return admin.events(page, limit);
	}

	@PatchMapping("/events/{id}")
	public AdminEventView setVisibility(@PathVariable UUID id, @Valid @RequestBody VisibilityRequest body) {
		return admin.setHidden(id, body.hiddenByAdmin());
	}

	/** Пользователи, новые сначала; {@code role} — фильтр по роли. */
	@GetMapping("/users")
	public PageResponse<AdminUserView> users(@RequestParam(required = false) Role role,
			@RequestParam(defaultValue = "1") @Min(1) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
		return admin.users(role, page, limit);
	}

	@PatchMapping("/users/{id}/role")
	public AdminUserView changeRole(@PathVariable UUID id, @Valid @RequestBody RoleRequest body) {
		return admin.changeRole(id, body.role());
	}

}
