package com.eventhub.common;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Часы приложения в UTC. Через бин, а не {@code Instant.now()}, чтобы в тестах время можно было подменить. */
@Configuration
public class ClockConfig {

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

}
