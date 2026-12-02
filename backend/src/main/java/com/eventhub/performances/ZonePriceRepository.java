package com.eventhub.performances;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ZonePriceRepository extends JpaRepository<ZonePrice, ZonePriceId> {

	@Query("select zp from ZonePrice zp where zp.performance.id = :performanceId")
	List<ZonePrice> findByPerformanceId(UUID performanceId);

	@Query("select zp from ZonePrice zp where zp.performance.id in :performanceIds")
	List<ZonePrice> findByPerformanceIds(Collection<UUID> performanceIds);

	/**
	 * Удалить все цены показа одним запросом. Нужно перед сменой зала и удалением показа: цены ссылаются на зоны
	 * старого зала, а внешние ключи {@code ON DELETE RESTRICT} не дадут удалить показ, пока цены есть.
	 */
	@Modifying(flushAutomatically = true)
	@Query("delete from ZonePrice zp where zp.performance.id = :performanceId")
	void deleteByPerformanceId(UUID performanceId);

	/** Все цены, связанные с залом: цены его показов и цены по его зонам. Первый шаг удаления зала. */
	@Modifying(flushAutomatically = true)
	@Query("""
			delete from ZonePrice zp
			where zp.performance.id in (select p.id from Performance p where p.venue.id = :venueId)
			   or zp.zone.id in (select z.id from SeatingZone z where z.venue.id = :venueId)""")
	void deleteByVenueId(UUID venueId);

}
