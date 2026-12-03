import { useQuery } from '@tanstack/react-query'
import { apiFetch } from './client.ts'
import type { EventDetails, ItemsResponse, PerformanceDetails, SeatView } from './types.ts'

/** Страница события и показа (раздел 5): открыты гостям. */

export const eventKey = (id: string) => ['event', id] as const
export const performanceKey = (id: string) => ['performance', id] as const
export const seatsKey = (id: string) => ['performance', id, 'seats'] as const

export function useEvent(id: string) {
  return useQuery({ queryKey: eventKey(id), queryFn: () => apiFetch<EventDetails>(`/api/events/${id}`) })
}

export function usePerformance(id: string) {
  return useQuery({
    queryKey: performanceKey(id),
    queryFn: () => apiFetch<PerformanceDetails>(`/api/performances/${id}`),
  })
}

/** Карта мест: всегда свежая при открытии экрана — места покупают и другие. */
export function useSeats(id: string) {
  return useQuery({
    queryKey: seatsKey(id),
    queryFn: async () => (await apiFetch<ItemsResponse<SeatView>>(`/api/performances/${id}/seats`)).items,
    staleTime: 0,
  })
}
