package com.eventhub.performances;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SeatRepository extends JpaRepository<Seat, UUID> {

	/**
	 * Места зала для карты: по зонам, затем по рядам и номерам. Ряды сначала по длине подписи,
	 * чтобы «2» шёл раньше «10», а «Z» раньше «AA».
	 */
	@Query("""
			select s from Seat s join fetch s.zone z
			where s.venue.id = :venueId
			order by z.sortOrder, length(s.rowLabel), s.rowLabel, s.seatNumber""")
	List<Seat> findSeatMap(UUID venueId);

}
