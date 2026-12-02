package com.eventhub.auth;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, UUID> {

	/** Email в базе всегда в нижнем регистре; передавайте уже приведённый. */
	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

}
