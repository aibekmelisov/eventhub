package com.eventhub.auth;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public interface UserRepository extends JpaRepository<User, UUID> {

	/** Email в базе всегда в нижнем регистре; передавайте уже приведённый. */
	Optional<User> findByEmail(String email);

	boolean existsByEmail(String email);

	boolean existsByRole(Role role);

	/**
	 * Пользователь для фильтра сессии — на каждом запросе. Один простой SELECT: своя транзакция ему не нужна,
	 * а блокировок строк обычное чтение в PostgreSQL не ждёт.
	 */
	@Transactional(propagation = Propagation.SUPPORTS)
	@Query("select u from User u where u.id = :id")
	Optional<User> findForSession(UUID id);

	Page<User> findAllByOrderByCreatedAtDescIdDesc(Pageable pageable);

	Page<User> findByRoleOrderByCreatedAtDescIdDesc(Role role, Pageable pageable);

}
