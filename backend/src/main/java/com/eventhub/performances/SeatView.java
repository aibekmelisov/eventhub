package com.eventhub.performances;

import java.util.UUID;

/** Место на карте показа (раздел 5): id, ряд, номер, зона и статус. */
public record SeatView(UUID id, String row, int number, UUID zoneId, SeatStatus status) {
}
