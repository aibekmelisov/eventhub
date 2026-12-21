package com.eventhub.performances;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PerformanceRepository extends JpaRepository<Performance, UUID> {

	/**
	 * Показ с блокировкой строки до конца транзакции (SELECT … FOR UPDATE). Через неё в очередь встают бронь и любое
	 * изменение показа. SQL написан явно: {@code @Lock(PESSIMISTIC_WRITE)} в Hibernate даёт более слабый FOR NO KEY UPDATE.
	 * Вызывать первым запросом транзакции: событие, цены и билеты, прочитанные после, уже свежие.
	 */
	@Query(value = "select * from performances where id = :id for update", nativeQuery = true)
	Optional<Performance> findByIdForUpdate(UUID id);

	/** Все показы события с блокировкой; по id, чтобы две транзакции брали строки в одном порядке и не заблокировали друг друга. */
	@Query(value = "select * from performances where event_id = :eventId order by id for update", nativeQuery = true)
	List<Performance> findByEventIdForUpdate(UUID eventId);

	/** Все показы зала с блокировкой, в том же порядке. */
	@Query(value = "select * from performances where venue_id = :venueId order by id for update", nativeQuery = true)
	List<Performance> findByVenueIdForUpdate(UUID venueId);

	/** Будущие показы события по времени, сразу с залом. */
	@Query("select p from Performance p join fetch p.venue where p.event.id = :eventId and p.startsAt > :now order by p.startsAt")
	List<Performance> findUpcomingByEventId(UUID eventId, Instant now);

	/** Все показы событий, сразу с залом, по времени. */
	@Query("select p from Performance p join fetch p.venue where p.event.id in :eventIds order by p.startsAt")
	List<Performance> findWithVenueByEventIds(Collection<UUID> eventIds);

}
