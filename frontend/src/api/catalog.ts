import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { apiFetch } from './client.ts'
import type { EventCategory, EventSummary, ItemsResponse, PageResponse } from './types.ts'

/** Каталог (раздел 5): поиск событий и список городов. Открыт гостям. */

/** Параметры GET /api/events. from и to — ISO 8601 в UTC, границы включительно. */
export interface EventSearchParams {
  q?: string
  city?: string
  category?: EventCategory
  from?: string
  to?: string
  page?: number
}

export function searchEvents(params: EventSearchParams): Promise<PageResponse<EventSummary>> {
  const query = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== '') {
      query.set(key, String(value))
    }
  }
  const search = query.toString()
  return apiFetch<PageResponse<EventSummary>>(search ? `/api/events?${search}` : '/api/events')
}

export async function fetchCities(): Promise<string[]> {
  return (await apiFetch<ItemsResponse<string>>('/api/cities')).items
}

/** Пока грузится новая страница или новый поиск, на экране остаётся прежний результат, а не пустота. */
export function useEventSearch(params: EventSearchParams) {
  return useQuery({
    queryKey: ['events', params],
    queryFn: () => searchEvents(params),
    placeholderData: keepPreviousData,
  })
}

export function useCities() {
  return useQuery({ queryKey: ['cities'], queryFn: fetchCities, staleTime: 5 * 60 * 1000 })
}
