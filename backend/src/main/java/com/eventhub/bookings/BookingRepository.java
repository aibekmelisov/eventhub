package com.eventhub.bookings;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

	boolean existsByReference(String reference);

}
