package com.eventhub.performances;

import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VenueRepository extends JpaRepository<Venue, UUID> {

	Page<Venue> findAllByOrderByCityAscNameAsc(Pageable pageable);

	/** Все залы по городу и названию: их немного, список для выбора зала идёт без страниц. */
	List<Venue> findAllByOrderByCityAscNameAsc();

}
