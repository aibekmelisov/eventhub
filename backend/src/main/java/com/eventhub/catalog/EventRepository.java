package com.eventhub.catalog;

import org.springframework.data.jpa.repository.Query;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<Event, UUID> {

	/** События организатора, новые сначала. */
	Page<Event> findByOrganizerIdOrderByCreatedAtDesc(UUID organizerId, Pageable pageable);

	/** Все события, включая черновики и скрытые, вместе с организатором; новые сначала. */
	@Query(value = "select e from Event e join fetch e.organizer order by e.createdAt desc",
			countQuery = "select count(e) from Event e")
	Page<Event> findAllWithOrganizer(Pageable pageable);

}
