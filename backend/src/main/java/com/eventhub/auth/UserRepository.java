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

	/**
	 * Пользователь для фильтра сессии — на каждом запросе. Без транзакции: в режиме WAL чтение не ждёт
	 * блокировку записи, а транзакция IMMEDIATE ждала бы её за каждой бронью. Если база занята дольше
	 * busy_timeout, ошибка возникла бы в фильтре, до общего обработчика ошибок, и стала бы 500.
	 */
	@Transactional(propagation = Propagation.SUPPORTS)
	@Query("select u from User u where u.id = :id")
	Optional<User> findForSession(UUID id);

	Page<User> findAllByOrderByCreatedAtDesc(Pageable pageable);

	Page<User> findByRoleOrderByCreatedAtDesc(Role role, Pageable pageable);

}
