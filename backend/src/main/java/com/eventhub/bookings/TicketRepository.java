package com.eventhub.bookings;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TicketRepository extends JpaRepository<Ticket, UUID> {

	/** Занятые места показа: место занято только активным билетом (раздел 6). */
	@Query("select t.seat.id from Ticket t where t.performance.id = :performanceId and t.status = com.eventhub.bookings.TicketStatus.ACTIVE")
	Set<UUID> findActiveSeatIds(UUID performanceId);

	/** Билеты брони вместе с местом и зоной. */
	@Query("select t from Ticket t join fetch t.seat s join fetch s.zone where t.booking.id = :bookingId")
	List<Ticket> findWithSeats(UUID bookingId);

	/** Число билетов в каждой из броней: строки {@code [id брони, число]}. Один запрос на страницу списка. */
	@Query("select t.booking.id, count(t) from Ticket t where t.booking.id in :bookingIds group by t.booking.id")
	List<Object[]> countByBookingIds(Collection<UUID> bookingIds);

}
