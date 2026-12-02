package com.eventhub.performances;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SeatingZoneRepository extends JpaRepository<SeatingZone, UUID> {

	List<SeatingZone> findByVenueIdOrderBySortOrderAscNameAsc(UUID venueId);

	List<SeatingZone> findByVenueIdInOrderBySortOrderAscNameAsc(Collection<UUID> venueIds);

	@Modifying(flushAutomatically = true)
	@Query("delete from SeatingZone z where z.venue.id = :venueId")
	void deleteByVenueId(UUID venueId);

}
