package com.eventhub.performances;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ZonePriceRepository extends JpaRepository<ZonePrice, ZonePriceId> {

	@Query("select zp from ZonePrice zp where zp.performance.id = :performanceId")
	List<ZonePrice> findByPerformanceId(UUID performanceId);

}
