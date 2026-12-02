package com.eventhub.bookings;

import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {

	/** Занятые места показа: место занято только активным билетом (раздел 6). */
	@Query("select t.seat.id from Ticket t where t.performance.id = :performanceId and t.status = com.eventhub.bookings.TicketStatus.ACTIVE")
	Set<UUID> findActiveSeatIds(UUID performanceId);

}
