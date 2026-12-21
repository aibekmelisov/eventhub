package com.eventhub.bookings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.Instant;
import java.util.UUID;

import com.eventhub.auth.User;
import com.eventhub.auth.UserRepository;
import com.eventhub.catalog.EventRepository;
import com.eventhub.common.PostgresTestConfig;
import com.eventhub.performances.Performance;
import com.eventhub.performances.PerformanceRepository;
import com.eventhub.performances.Seat;
import com.eventhub.performances.SeatRepository;
import com.eventhub.performances.VenueRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.ConstraintViolationException.ConstraintKind;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

// Правила, которые держит сама база (schema.sql), а не код сервисов: даже при ошибке в коде
// база не даст продать место дважды или потерять историю продаж.
// Запись идёт через репозитории, как в будущих сервисах. Каждый тест откатывается.
@SpringBootTest
@Import(PostgresTestConfig.class)
@Transactional
class TicketDatabaseRulesTests {

	// id из начальных данных (V2__seed.sql и db/dev)
	private static final UUID CUSTOMER = UUID.fromString("a0000000-0000-4000-8000-000000000003");
	private static final UUID BISHKEK_VENUE = UUID.fromString("b0000000-0000-4000-8000-000000000001");
	private static final UUID SEAT_A12 = UUID.fromString("d1000000-0000-4000-8000-000000000112");
	private static final UUID CONCERT = UUID.fromString("e0000000-0000-4000-8000-000000000001");

	@Autowired private UserRepository users;
	@Autowired private VenueRepository venues;
	@Autowired private SeatRepository seats;
	@Autowired private EventRepository events;
	@Autowired private PerformanceRepository performances;
	@Autowired private BookingRepository bookings;
	@Autowired private TicketRepository tickets;

	@Autowired
	private JdbcTemplate jdbc;

	@PersistenceContext
	private EntityManager entityManager;

	private User customer;

	private Seat seat;

	private Performance performance;

	@BeforeEach
	void createOwnPerformance() {
		// Свой показ на каждый тест: на нём ещё нет билетов, какие бы данные ни были в базе.
		customer = users.findById(CUSTOMER).orElseThrow();
		seat = seats.findById(SEAT_A12).orElseThrow();
		performance = performances.save(new Performance(
				events.findById(CONCERT).orElseThrow(),
				venues.findById(BISHKEK_VENUE).orElseThrow(),
				Instant.parse("2027-01-15T13:00:00Z")));
	}

	@Test
	void ticketForMissingSeatIsNotSaved() {
		UUID missingSeatId = UUID.randomUUID();
		Seat missingSeat = entityManager.getReference(Seat.class, missingSeatId); // ссылка без проверки в базе
		Booking booking = bookings.save(new Booking("TST00001", customer, performance, 3500));

		assertRejectedByDatabase(() -> tickets.saveAndFlush(new Ticket(booking, performance, missingSeat, 3500)),
				ConstraintKind.FOREIGN_KEY, "violates foreign key constraint");

		assertThat(ticketsInDatabase(missingSeatId, null)).isZero();
	}

	@Test
	void secondActiveTicketForSameSeatAndPerformanceIsNotSaved() {
		sell(seat, "TST00001");

		// UNIQUE — по этому виду сервис бронирования на шаге 9 поймёт, что место занято, и ответит 409 SEAT_UNAVAILABLE.
		assertRejectedByDatabase(() -> sell(seat, "TST00002"),
				ConstraintKind.UNIQUE, "uq_active_ticket_per_seat");

		assertThat(ticketsInDatabase(seat.getId(), null)).isEqualTo(1);
	}

	@Test
	void seatCanBeSoldAgainAfterCancellation() {
		Ticket first = sell(seat, "TST00001");

		// Отмена, как в разделе 6: бронь и её билеты получают статус CANCELLED.
		first.setStatus(TicketStatus.CANCELLED);
		first.getBooking().setStatus(BookingStatus.CANCELLED);
		first.getBooking().setCancelledAt(Instant.parse("2026-12-02T10:00:00Z"));
		tickets.saveAndFlush(first);

		Ticket second = sell(seat, "TST00002");

		assertThat(second.getStatus()).isEqualTo(TicketStatus.ACTIVE);
		// Отменённый билет остаётся в базе для истории; активный на это место ровно один.
		assertThat(ticketsInDatabase(seat.getId(), null)).isEqualTo(2);
		assertThat(ticketsInDatabase(seat.getId(), TicketStatus.ACTIVE)).isEqualTo(1);
	}

	// Решение из раздела 12 (вопрос 1): «есть билеты» — любой билет, активный или отменённый.
	@ParameterizedTest
	@EnumSource(TicketStatus.class)
	void seatWithTicketsCannotBeDeleted(TicketStatus status) {
		Ticket ticket = sell(seat, "TST00001");
		ticket.setStatus(status);
		tickets.flush();
		entityManager.clear(); // удаляем место «с чистого листа», чтобы отказ пришёл от базы, а не от Hibernate

		assertRejectedByDatabase(() -> {
			seats.delete(seats.findById(SEAT_A12).orElseThrow());
			seats.flush();
		}, ConstraintKind.FOREIGN_KEY, "violates foreign key constraint");

		assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM seats WHERE id = ?", Integer.class, SEAT_A12))
				.isEqualTo(1);
	}

	// Продажа одного места: бронь и билет, как в шагах 7–8 бронирования (раздел 6).
	private Ticket sell(Seat seatToSell, String reference) {
		Booking booking = bookings.save(new Booking(reference, customer, performance, 3500));
		return tickets.saveAndFlush(new Ticket(booking, performance, seatToSell, 3500));
	}

	// Билеты на место в показе этого теста, прямо из базы; status = null — с любым статусом.
	private int ticketsInDatabase(UUID seatId, TicketStatus status) {
		String sql = "SELECT COUNT(*) FROM tickets WHERE performance_id = ? AND seat_id = ?"
				+ (status == null ? "" : " AND status = '" + status.name() + "'");
		return jdbc.queryForObject(sql, Integer.class, performance.getId(), seatId);
	}

	// Запись отклонила база: Spring выдаёт DataIntegrityViolationException, в причине — вид ограничения,
	// а в самом низу цепочки — исходный текст ошибки PostgreSQL.
	// После ошибки PostgreSQL прерывает всю транзакцию, поэтому возвращаемся к точке сохранения: дальше тест читает базу.
	private void assertRejectedByDatabase(ThrowingCallable action, ConstraintKind kind, String databaseMessage) {
		jdbc.execute("SAVEPOINT before_action");
		Throwable thrown = catchThrowable(action);
		jdbc.execute("ROLLBACK TO SAVEPOINT before_action");

		assertThat(thrown).isInstanceOf(DataIntegrityViolationException.class);
		assertThat(constraintKind(thrown)).isEqualTo(kind);
		assertThat(thrown).rootCause().hasMessageContaining(databaseMessage);
	}

	private static ConstraintKind constraintKind(Throwable thrown) {
		for (Throwable cause = thrown; cause != null; cause = cause.getCause()) {
			if (cause instanceof ConstraintViolationException violation) {
				return violation.getKind();
			}
		}
		return null;
	}

}
