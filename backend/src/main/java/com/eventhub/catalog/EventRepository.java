package com.eventhub.catalog;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EventRepository extends JpaRepository<Event, UUID> {

	/** События организатора, новые сначала. */
	Page<Event> findByOrganizerIdOrderByCreatedAtDesc(UUID organizerId, Pageable pageable);

}
