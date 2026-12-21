package com.eventhub.admin;

import java.util.UUID;

import com.eventhub.auth.Role;
import com.eventhub.auth.User;
import com.eventhub.auth.UserRepository;
import com.eventhub.catalog.Event;
import com.eventhub.catalog.EventRepository;
import com.eventhub.common.ApiException;
import com.eventhub.common.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Видимость событий и роли пользователей (раздел 5, кабинет администратора). */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class AdminService {

	private final EventRepository events;

	private final UserRepository users;

	public AdminService(EventRepository events, UserRepository users) {
		this.events = events;
		this.users = users;
	}

	@Transactional(readOnly = true)
	public PageResponse<AdminEventView> events(int page, int limit) {
		Page<Event> found = events.findAllWithOrganizer(PageRequest.of(page - 1, limit));
		return new PageResponse<>(found.map(AdminEventView::of).getContent(), found.getTotalElements(), page, limit);
	}

	/** Скрытое событие пропадает из каталога и не бронируется; уже купленные билеты остаются в силе. */
	@Transactional
	public AdminEventView setHidden(UUID eventId, boolean hidden) {
		Event event = events.findByIdForUpdate(eventId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Event not found"));
		event.setHiddenByAdmin(hidden);
		return AdminEventView.of(event);
	}

	@Transactional(readOnly = true)
	public PageResponse<AdminUserView> users(Role role, int page, int limit) {
		PageRequest pageable = PageRequest.of(page - 1, limit);
		Page<User> found = role == null
				? users.findAllByOrderByCreatedAtDescIdDesc(pageable)
				: users.findByRoleOrderByCreatedAtDescIdDesc(role, pageable);
		return new PageResponse<>(found.map(AdminUserView::of).getContent(), found.getTotalElements(), page, limit);
	}

	/**
	 * Назначить роль ORGANIZER или CUSTOMER (раздел 5). Роль администратора не выдаётся и не меняется — ни чужая,
	 * ни своя: 403 (раздел 8, решение). Новая роль действует сразу: фильтр сессии читает её из базы на каждом запросе.
	 */
	@Transactional
	public AdminUserView changeRole(UUID userId, Role newRole) {
		User user = users.findById(userId)
				.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "User not found"));
		if (user.getRole() == Role.ADMIN || newRole == Role.ADMIN) {
			throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "The administrator role cannot be granted or changed");
		}
		user.setRole(newRole);
		return AdminUserView.of(user);
	}

}
