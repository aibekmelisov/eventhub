package com.eventhub.bookings;

import static com.eventhub.bookings.BookingFixtures.bookingRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;

import com.eventhub.bookings.BookingFixtures.Hall;
import com.eventhub.catalog.Event;
import com.eventhub.common.PostgresTestConfig;
import com.eventhub.performances.Performance;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

// Страховка шага 9 (раздел 6): если проверка занятости пропустила занятое место (ошибка в коде),
// вторую продажу остановит уникальный индекс. Нарушение всплывает при flush, а не в save(),
// и должно стать 409 SEAT_UNAVAILABLE, а не 500. Обычным путём сюда не попасть — шаг 6 раньше,
// поэтому здесь он намеренно «слепнет» через spy.
@SpringBootTest
@Import(PostgresTestConfig.class)
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BookingSafetyNetTests {

	@Autowired private MockMvc mvc;
	@Autowired private ApplicationContext context;

	@MockitoSpyBean
	private TicketRepository tickets;

	private BookingFixtures fixtures;
	private Hall hall;
	private Event event;

	@BeforeAll
	void createHall() {
		fixtures = new BookingFixtures(context);
		hall = fixtures.createHall();
		event = fixtures.createEvent();
	}

	@AfterAll
	void hideTestEvent() {
		fixtures.hide(event);
	}

	@Test
	void uniqueIndexViolationAtFlushBecomes409NotA500() throws Exception {
		Performance performance = fixtures.createPerformance(event, hall, Instant.now().plus(30, ChronoUnit.DAYS));
		mvc.perform(bookingRequest(fixtures.newCustomer(), performance, hall.a1())).andExpect(status().isCreated());

		// Шаг 6 «не замечает» проданное место — как если бы в его запросе была ошибка.
		doReturn(Set.of()).when(tickets).findActiveSeatIds(performance.getId());

		mvc.perform(bookingRequest(fixtures.newCustomer(), performance, hall.a1()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SEAT_UNAVAILABLE"));

		// Вторая бронь откатилась целиком: билет и бронь — по одному.
		assertThat(fixtures.activeTickets(performance, hall.a1())).isEqualTo(1);
		assertThat(fixtures.bookingsOf(performance)).isEqualTo(1);
	}

}
