package com.eventhub.bookings;

import static com.eventhub.bookings.BookingFixtures.bookingRequest;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.eventhub.bookings.BookingFixtures.Hall;
import com.eventhub.catalog.Event;
import com.eventhub.performances.Performance;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;

// Тест конкурентности (раздел 10): 20 покупателей одновременно бронируют одно место одного показа.
// Без @Transactional: каждая бронь фиксируется в своей транзакции. Транзакция самого теста держала бы
// блокировку записи IMMEDIATE, и все 20 потоков упёрлись бы в неё.
@SpringBootTest(properties = "spring.datasource.url=jdbc:sqlite:target/eventhub_test.db")
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BookingConcurrencyTests {

	private static final int CUSTOMERS = 20;

	@Autowired private MockMvc mvc;
	@Autowired private ApplicationContext context;

	private BookingFixtures fixtures;
	private Hall hall;
	private Event event;
	private final List<Cookie> customers = new ArrayList<>();
	private ExecutorService threads;

	// Покупатели и их сессии — один раз на весь класс, а не на каждый из 50 повторов.
	@BeforeAll
	void createCustomersOnce() {
		fixtures = new BookingFixtures(context);
		hall = fixtures.createHall();
		event = fixtures.createEvent();
		for (int i = 0; i < CUSTOMERS; i++) {
			customers.add(fixtures.newCustomer());
		}
		threads = Executors.newFixedThreadPool(CUSTOMERS);
	}

	@AfterAll
	void cleanUp() {
		threads.shutdownNow();
		fixtures.hide(event);
	}

	// Редкую гонку один запуск не поймает, поэтому 50 повторов.
	@RepeatedTest(50)
	void onlyOneOfTwentySimultaneousBookingsOfOneSeatSucceeds() throws Exception {
		// Свой показ на каждый повтор: место A1 на нём ещё свободно.
		Performance performance = fixtures.createPerformance(event, hall, Instant.now().plus(30, ChronoUnit.DAYS));

		CountDownLatch ready = new CountDownLatch(CUSTOMERS);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<MockHttpServletResponse>> futures = new ArrayList<>();
		for (Cookie customer : customers) {
			futures.add(threads.submit(() -> {
				ready.countDown();
				start.await(); // все потоки ждут общего сигнала
				return mvc.perform(bookingRequest(customer, performance, hall.a1())).andReturn().getResponse();
			}));
		}
		ready.await();
		start.countDown(); // старт: 20 запросов одновременно

		List<Integer> statuses = new ArrayList<>();
		for (Future<MockHttpServletResponse> future : futures) {
			MockHttpServletResponse response = future.get(30, TimeUnit.SECONDS);
			statuses.add(response.getStatus());
			if (response.getStatus() == 409) {
				assertThat(response.getContentAsString()).contains("\"code\":\"SEAT_UNAVAILABLE\"");
			}
		}

		assertThat(statuses).as("коды ответов").containsOnly(201, 409);
		assertThat(Collections.frequency(statuses, 201)).as("успешных броней").isEqualTo(1);
		assertThat(Collections.frequency(statuses, 409)).as("отказов 409").isEqualTo(CUSTOMERS - 1);
		assertThat(fixtures.activeTickets(performance, hall.a1())).as("активных билетов на место").isEqualTo(1);
		assertThat(fixtures.bookingsOf(performance)).as("броней на показ").isEqualTo(1);
	}

}
