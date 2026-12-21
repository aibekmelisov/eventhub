package com.eventhub.performances;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface VenueRepository extends JpaRepository<Venue, UUID> {

	/** Зал с блокировкой строки — перед его изменением и удалением. */
	@Query(value = "select * from venues where id = :id for update", nativeQuery = true)
	Optional<Venue> findByIdForUpdate(UUID id);

	/** Зал, который нельзя удалить до конца транзакции (FOR SHARE): в него добавляют показ, зону или места. */
	@Lock(LockModeType.PESSIMISTIC_READ)
	@Query("select v from Venue v where v.id = :id")
	Optional<Venue> findByIdForShare(UUID id);

	/** {@code id} последним: у залов с одинаковым названием порядок тоже однозначный, и страницы не путаются. */
	Page<Venue> findAllByOrderByCityAscNameAscIdAsc(Pageable pageable);

	/** Все залы по городу и названию: их немного, список для выбора зала идёт без страниц. */
	List<Venue> findAllByOrderByCityAscNameAscIdAsc();

}
