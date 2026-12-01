package com.eventhub.performances;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SeatingZoneRepository extends JpaRepository<SeatingZone, UUID> {
}
