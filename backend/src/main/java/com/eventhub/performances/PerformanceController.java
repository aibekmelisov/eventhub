package com.eventhub.performances;

import java.util.UUID;

import com.eventhub.common.ItemsResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Показ и карта мест (раздел 5); открыто всем, включая гостей. */
@RestController
@RequestMapping("/api/performances")
public class PerformanceController {

	private final PerformanceService service;

	public PerformanceController(PerformanceService service) {
		this.service = service;
	}

	@GetMapping("/{id}")
	public PerformanceDetails performance(@PathVariable UUID id) {
		return service.details(id);
	}

	@GetMapping("/{id}/seats")
	public ItemsResponse<SeatView> seats(@PathVariable UUID id) {
		return new ItemsResponse<>(service.seatMap(id));
	}

}
