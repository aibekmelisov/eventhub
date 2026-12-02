package com.eventhub.common;

import java.util.List;

/** Страница списка (раздел 5): {@code items}, {@code total}, {@code page} (с 1) и {@code limit}. */
public record PageResponse<T>(List<T> items, long total, int page, int limit) {
}
