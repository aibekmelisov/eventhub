package com.eventhub.common;

import java.util.List;

/** Список без страниц, например города или карта мест: {@code {"items": [...]}}. */
public record ItemsResponse<T>(List<T> items) {
}
