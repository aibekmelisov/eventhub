package com.eventhub.organizer;

import java.util.UUID;

import com.eventhub.auth.CurrentUser;
import com.eventhub.common.ApiException;
import com.eventhub.common.ItemsResponse;
import com.eventhub.common.PageResponse;
import com.eventhub.performances.VenueSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Кабинет организатора (раздел 5). Доступ только с ролью ORGANIZER — правило в {@code SecurityConfig}. */
@RestController
@RequestMapping("/api/organizer")
public class OrganizerController {

	private final OrganizerService service;

	public OrganizerController(OrganizerService service) {
		this.service = service;
	}

	/** Все залы: в API организатора нет другого способа узнать venueId для нового показа. */
	@GetMapping("/venues")
	public ItemsResponse<VenueSummary> venues() {
		return new ItemsResponse<>(service.venues());
	}

	@GetMapping("/events")
	public PageResponse<OrganizerEventView> events(@AuthenticationPrincipal CurrentUser organizer,
			@RequestParam(defaultValue = "1") @Min(1) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
		return service.events(organizer.id(), page, limit);
	}

	@PostMapping("/events")
	public ResponseEntity<OrganizerEventView> createEvent(@AuthenticationPrincipal CurrentUser organizer,
			@Valid @RequestBody EventRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.createEvent(organizer.id(), body));
	}

	@PatchMapping("/events/{id}")
	public OrganizerEventView updateEvent(@AuthenticationPrincipal CurrentUser organizer, @PathVariable UUID id,
			@Valid @RequestBody EventPatch body) {
		return service.updateEvent(organizer.id(), id, body);
	}

	@PostMapping("/events/{id}/performances")
	public ResponseEntity<OrganizerPerformanceView> createPerformance(@AuthenticationPrincipal CurrentUser organizer,
			@PathVariable UUID id, @Valid @RequestBody PerformanceRequest body) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.createPerformance(organizer.id(), id, body));
	}

	@PatchMapping("/performances/{id}")
	public OrganizerPerformanceView updatePerformance(@AuthenticationPrincipal CurrentUser organizer,
			@PathVariable UUID id, @RequestBody PerformancePatch body) {
		return service.updatePerformance(organizer.id(), id, body);
	}

	@DeleteMapping("/performances/{id}")
	public ResponseEntity<Void> deletePerformance(@AuthenticationPrincipal CurrentUser organizer, @PathVariable UUID id) {
		service.deletePerformance(organizer.id(), id);
		return ResponseEntity.noContent().build();
	}

	@PutMapping("/performances/{id}/prices")
	public OrganizerPerformanceView setPrices(@AuthenticationPrincipal CurrentUser organizer, @PathVariable UUID id,
			@Valid @RequestBody PricesRequest body) {
		if (body.hasDuplicateZones()) {
			throw ApiException.invalidField("prices", "must not contain the same zone twice");
		}
		return service.setPrices(organizer.id(), id, body);
	}

	@GetMapping("/performances/{id}/bookings")
	public PerformanceSales sales(@AuthenticationPrincipal CurrentUser organizer, @PathVariable UUID id) {
		return service.sales(organizer.id(), id);
	}

}
