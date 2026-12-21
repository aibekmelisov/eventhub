package com.eventhub.catalog;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EventRepository extends JpaRepository<Event, UUID> {

	/**
	 * Событие с блокировкой строки. Hibernate при сохранении пишет все колонки, поэтому без блокировки правка организатора
	 * могла бы вернуть старое {@code hidden_by_admin} поверх решения администратора, и наоборот.
	 */
	@Query(value = "select * from events where id = :id for update", nativeQuery = true)
	Optional<Event> findByIdForUpdate(UUID id);

	/** События организатора, новые сначала; {@code id} — чтобы события одной секунды не путались между страницами. */
	Page<Event> findByOrganizerIdOrderByCreatedAtDescIdDesc(UUID organizerId, Pageable pageable);

	/** Все события, включая черновики и скрытые, вместе с организатором; новые сначала. */
	@Query(value = "select e from Event e join fetch e.organizer order by e.createdAt desc, e.id desc",
			countQuery = "select count(e) from Event e")
	Page<Event> findAllWithOrganizer(Pageable pageable);

}
