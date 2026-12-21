package com.eventhub.bookings;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Брони. Все запросы «моих броней» ограничены покупателем: чужая бронь просто не находится, и API отвечает 404.
 * «Сейчас» передаётся параметром. В сортировках {@code id} последним: порядок однозначный, и страницы не путаются.
 */
public interface BookingRepository extends JpaRepository<Booking, UUID> {

	boolean existsByReference(String reference);

	Optional<Booking> findByReference(String reference);

	/** Все брони показа вместе с покупателем, старые сначала: продажи в кабинете организатора. */
	@Query("select b from Booking b join fetch b.customer where b.performance.id = :performanceId order by b.createdAt, b.reference")
	List<Booking> findByPerformanceWithCustomer(UUID performanceId);

	/** Бронь покупателя с блокировкой строки — перед отменой: вторая отмена ждёт и видит уже отменённую бронь. */
	@Query(value = "select * from bookings where reference = :reference and customer_id = :customerId for update", nativeQuery = true)
	Optional<Booking> findOwnedForUpdate(String reference, UUID customerId);

	/** Бронь покупателя по референсу, сразу с показом, событием и залом. */
	@Query("""
			select b from Booking b join fetch b.performance p join fetch p.event join fetch p.venue
			where b.reference = :reference and b.customer.id = :customerId""")
	Optional<Booking> findOwned(String reference, UUID customerId);

	/** upcoming: подтверждённые, показ ещё не начался; ближайшие сначала. */
	@Query(value = """
			select b from Booking b join fetch b.performance p join fetch p.event join fetch p.venue
			where b.customer.id = :customerId and b.status = com.eventhub.bookings.BookingStatus.CONFIRMED
			and p.startsAt > :now
			order by p.startsAt, b.createdAt, b.id""",
			countQuery = """
			select count(b) from Booking b
			where b.customer.id = :customerId and b.status = com.eventhub.bookings.BookingStatus.CONFIRMED
			and b.performance.startsAt > :now""")
	Page<Booking> findUpcoming(UUID customerId, Instant now, Pageable pageable);

	/** past: подтверждённые, показ уже начался; последние сначала. */
	@Query(value = """
			select b from Booking b join fetch b.performance p join fetch p.event join fetch p.venue
			where b.customer.id = :customerId and b.status = com.eventhub.bookings.BookingStatus.CONFIRMED
			and p.startsAt <= :now
			order by p.startsAt desc, b.createdAt desc, b.id desc""",
			countQuery = """
			select count(b) from Booking b
			where b.customer.id = :customerId and b.status = com.eventhub.bookings.BookingStatus.CONFIRMED
			and b.performance.startsAt <= :now""")
	Page<Booking> findPast(UUID customerId, Instant now, Pageable pageable);

	/** cancelled: все отменённые; свежие по {@code cancelled_at} сначала. */
	@Query(value = """
			select b from Booking b join fetch b.performance p join fetch p.event join fetch p.venue
			where b.customer.id = :customerId and b.status = com.eventhub.bookings.BookingStatus.CANCELLED
			order by b.cancelledAt desc, b.createdAt desc, b.id desc""",
			countQuery = """
			select count(b) from Booking b
			where b.customer.id = :customerId and b.status = com.eventhub.bookings.BookingStatus.CANCELLED""")
	Page<Booking> findCancelled(UUID customerId, Pageable pageable);

}
