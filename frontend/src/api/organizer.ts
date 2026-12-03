import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiFetch } from './client.ts'
import { findInPages, jsonBody, withQuery } from './query.ts'
import type {
  EventCategory,
  ItemsResponse,
  OrganizerEventView,
  OrganizerPerformanceView,
  PageResponse,
  PerformanceSales,
  VenueSummary,
} from './types.ts'

/** Кабинет организатора (раздел 5). После любого изменения список событий перечитывается. */

const EVENTS = '/api/organizer/events'

export interface EventInput {
  title: string
  category: EventCategory
  description: string
  imageUrl: string
}

export function useOrganizerEvents(page: number) {
  return useQuery({
    queryKey: ['organizer', 'events', page],
    queryFn: () => apiFetch<PageResponse<OrganizerEventView>>(withQuery(EVENTS, { page })),
  })
}

export function useOrganizerEvent(id: string) {
  return useQuery({
    queryKey: ['organizer', 'event', id],
    queryFn: () => findInPages<OrganizerEventView>(EVENTS, id),
  })
}

export function useOrganizerVenues() {
  return useQuery({
    queryKey: ['organizer', 'venues'],
    queryFn: async () => (await apiFetch<ItemsResponse<VenueSummary>>('/api/organizer/venues')).items,
    staleTime: 5 * 60 * 1000,
  })
}

export function usePerformanceSales(performanceId: string, enabled: boolean) {
  return useQuery({
    queryKey: ['organizer', 'sales', performanceId],
    queryFn: () => apiFetch<PerformanceSales>(`/api/organizer/performances/${performanceId}/bookings`),
    enabled,
  })
}

/** Мутация кабинета: по успеху перечитать всё, что под ключом organizer. */
function useOrganizerMutation<TInput, TResult>(mutationFn: (input: TInput) => Promise<TResult>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['organizer'] }),
  })
}

export function useCreateEvent() {
  return useOrganizerMutation((input: Pick<EventInput, 'title' | 'category'>) =>
    apiFetch<OrganizerEventView>(EVENTS, { method: 'POST', body: jsonBody(input) }),
  )
}

/** PATCH: меняются только переданные поля; пустая строка в description или imageUrl стирает значение. */
export function useUpdateEvent(id: string) {
  return useOrganizerMutation((patch: Partial<EventInput> & { published?: boolean }) =>
    apiFetch<OrganizerEventView>(`${EVENTS}/${id}`, { method: 'PATCH', body: jsonBody(patch) }),
  )
}

export function useCreatePerformance(eventId: string) {
  return useOrganizerMutation((input: { venueId: string; startsAt: string }) =>
    apiFetch<OrganizerPerformanceView>(`${EVENTS}/${eventId}/performances`, { method: 'POST', body: jsonBody(input) }),
  )
}

export function useUpdatePerformance() {
  return useOrganizerMutation(({ id, ...patch }: { id: string; venueId?: string; startsAt?: string }) =>
    apiFetch<OrganizerPerformanceView>(`/api/organizer/performances/${id}`, { method: 'PATCH', body: jsonBody(patch) }),
  )
}

export function useDeletePerformance() {
  return useOrganizerMutation((id: string) =>
    apiFetch<void>(`/api/organizer/performances/${id}`, { method: 'DELETE' }),
  )
}

export function useSetPrices() {
  return useOrganizerMutation(({ id, prices }: { id: string; prices: { zoneId: string; priceCents: number }[] }) =>
    apiFetch<OrganizerPerformanceView>(`/api/organizer/performances/${id}/prices`, {
      method: 'PUT',
      body: jsonBody({ prices }),
    }),
  )
}
