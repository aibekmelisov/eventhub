package com.eventhub.performances;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SeatRepository extends JpaRepository<Seat, UUID> {

	/** Место с блокировкой строки — перед удалением. */
	@Query(value = "select * from seats where id = :id for update", nativeQuery = true)
	Optional<Seat> findByIdForUpdate(UUID id);

	/**
	 * Места брони (FOR SHARE): удалить их до конца транзакции нельзя, а брони тех же мест на другие показы не ждут.
	 * По id, чтобы транзакции брали строки в одном порядке.
	 */
	@Lock(LockModeType.PESSIMISTIC_READ)
	@Query("select s from Seat s where s.id in :ids order by s.id")
	List<Seat> findAllByIdForShare(Collection<UUID> ids);

	/**
	 * Места зала для карты: по зонам, затем по рядам и номерам. Ряды сначала по длине подписи,
	 * чтобы «2» шёл раньше «10», а «Z» раньше «AA».
	 */
	@Query("""
			select s from Seat s join fetch s.zone z
			where s.venue.id = :venueId
			order by z.sortOrder, length(s.rowLabel), s.rowLabel, s.seatNumber""")
	List<Seat> findSeatMap(UUID venueId);

	/** Места нескольких залов вместе с зоной — для списка залов в кабинете администратора. */
	@Query("select s from Seat s join fetch s.zone where s.venue.id in :venueIds")
	List<Seat> findByVenueIds(Collection<UUID> venueIds);

	/** Ряд и номер всех мест зала: строки {@code [ряд, номер]} — чтобы найти дубль до вставки. */
	@Query("select s.rowLabel, s.seatNumber from Seat s where s.venue.id = :venueId")
	List<Object[]> findLabelsByVenueId(UUID venueId);

	@Modifying(flushAutomatically = true)
	@Query("delete from Seat s where s.venue.id = :venueId")
	void deleteByVenueId(UUID venueId);

}
