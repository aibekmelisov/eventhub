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

	/** Билеты показа вместе с местом и зоной — для продаж в кабинете организатора. */
	@Query("select t from Ticket t join fetch t.seat s join fetch s.zone where t.performance.id = :performanceId")
	List<Ticket> findByPerformanceWithSeats(UUID performanceId);

	/** Число билетов в каждой из броней: строки {@code [id брони, число]}. Один запрос на страницу списка. */
	@Query("select t.booking.id, count(t) from Ticket t where t.booking.id in :bookingIds group by t.booking.id")
	List<Object[]> countByBookingIds(Collection<UUID> bookingIds);

	/**
	 * «Есть билеты» у показа — любой билет, активный или отменённый (раздел 6, решение; раздел 12, вопрос 1):
	 * отменённый билет тоже ссылается на место зала и хранит историю.
	 */
	boolean existsByPerformanceId(UUID performanceId);

	/** «Есть билеты» хотя бы у одного показа события — тоже любые, в том числе отменённые. */
	@Query("select count(t) > 0 from Ticket t where t.performance.event.id = :eventId")
	boolean existsByEventId(UUID eventId);

	/** Для каждого показа: {@code [id показа, всего билетов, активных билетов]}. */
	@Query("""
			select t.performance.id, count(t),
			       sum(case when t.status = com.eventhub.bookings.TicketStatus.ACTIVE then 1 else 0 end)
			from Ticket t where t.performance.id in :performanceIds group by t.performance.id""")
	List<Object[]> countByPerformanceIds(Collection<UUID> performanceIds);

	/** «Есть билеты» у места — любой билет, в том числе отменённый: он хранит историю и ссылается на место. */
	boolean existsBySeatId(UUID seatId);

	/** Есть ли хоть один билет (любой) на показы этого зала или на его места. */
	@Query("select count(t) > 0 from Ticket t where t.performance.venue.id = :venueId or t.seat.venue.id = :venueId")
	boolean existsByVenueId(UUID venueId);

	/** Места этих залов, на которые есть хоть один билет (любой). */
	@Query("select distinct t.seat.id from Ticket t where t.seat.venue.id in :venueIds")
	Set<UUID> findSeatIdsWithTickets(Collection<UUID> venueIds);

}
