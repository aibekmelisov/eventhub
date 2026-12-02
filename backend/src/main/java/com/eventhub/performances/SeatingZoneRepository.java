package com.eventhub.performances;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SeatingZoneRepository extends JpaRepository<SeatingZone, UUID> {

	List<SeatingZone> findByVenueIdOrderBySortOrderAscNameAsc(UUID venueId);

	List<SeatingZone> findByVenueIdInOrderBySortOrderAscNameAsc(Collection<UUID> venueIds);

}
