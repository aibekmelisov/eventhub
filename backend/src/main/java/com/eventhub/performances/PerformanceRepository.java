package com.eventhub.performances;

import org.springframework.data.jpa.repository.Modifying;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PerformanceRepository extends JpaRepository<Performance, UUID> {

	/** Будущие показы события по времени, сразу с залом. {@code now} сравнивается с текстом UTC через конвертер. */
	@Query("select p from Performance p join fetch p.venue where p.event.id = :eventId and p.startsAt > :now order by p.startsAt")
	List<Performance> findUpcomingByEventId(UUID eventId, Instant now);

	/** Все показы событий, сразу с залом, по времени. */
	@Query("select p from Performance p join fetch p.venue where p.event.id in :eventIds order by p.startsAt")
	List<Performance> findWithVenueByEventIds(Collection<UUID> eventIds);

	@Modifying(flushAutomatically = true)
	@Query("delete from Performance p where p.venue.id = :venueId")
	void deleteByVenueId(UUID venueId);

}
