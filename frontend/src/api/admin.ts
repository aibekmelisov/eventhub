import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiFetch } from './client.ts'
import { findInPages, jsonBody, withQuery } from './query.ts'
import type { AdminEventView, AdminUserView, AdminVenueView, PageResponse, Role } from './types.ts'

/** Кабинет администратора (раздел 5). После любого изменения данные кабинета перечитываются. */

const VENUES = '/api/admin/venues'

export interface VenueInput {
  name: string
  city: string
  address: string
  timezone: string
}

export function useAdminVenues(page: number) {
  return useQuery({
    queryKey: ['admin', 'venues', page],
    queryFn: () => apiFetch<PageResponse<AdminVenueView>>(withQuery(VENUES, { page })),
  })
}

export function useAdminVenue(id: string) {
  return useQuery({ queryKey: ['admin', 'venue', id], queryFn: () => findInPages<AdminVenueView>(VENUES, id) })
}

export function useAdminEvents(page: number) {
  return useQuery({
    queryKey: ['admin', 'events', page],
    queryFn: () => apiFetch<PageResponse<AdminEventView>>(withQuery('/api/admin/events', { page })),
  })
}

export function useAdminUsers(role: Role | '', page: number) {
  return useQuery({
    queryKey: ['admin', 'users', role, page],
    queryFn: () => apiFetch<PageResponse<AdminUserView>>(withQuery('/api/admin/users', { role, page })),
  })
}

function useAdminMutation<TInput, TResult>(mutationFn: (input: TInput) => Promise<TResult>) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn,
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ['admin'] })
      // Скрытие события и правка залов меняют и каталог.
      void queryClient.invalidateQueries({ queryKey: ['events'] })
    },
  })
}

export function useCreateVenue() {
  return useAdminMutation((input: VenueInput) =>
    apiFetch<AdminVenueView>(VENUES, { method: 'POST', body: jsonBody(input) }),
  )
}

export function useUpdateVenue(id: string) {
  return useAdminMutation((patch: Partial<VenueInput>) =>
    apiFetch<AdminVenueView>(`${VENUES}/${id}`, { method: 'PATCH', body: jsonBody(patch) }),
  )
}

export function useDeleteVenue() {
  return useAdminMutation((id: string) => apiFetch<void>(`${VENUES}/${id}`, { method: 'DELETE' }))
}

export function useAddZone(venueId: string) {
  return useAdminMutation((input: { name: string; sortOrder: number }) =>
    apiFetch<AdminVenueView>(`${VENUES}/${venueId}/zones`, { method: 'POST', body: jsonBody(input) }),
  )
}

export function useAddSeats() {
  return useAdminMutation(({ zoneId, seats }: { zoneId: string; seats: { row: string; number: number }[] }) =>
    apiFetch<AdminVenueView>(`/api/admin/zones/${zoneId}/seats`, { method: 'POST', body: jsonBody({ seats }) }),
  )
}

export function useDeleteSeat() {
  return useAdminMutation((id: string) => apiFetch<void>(`/api/admin/seats/${id}`, { method: 'DELETE' }))
}

export function useSetEventHidden() {
  return useAdminMutation(({ id, hiddenByAdmin }: { id: string; hiddenByAdmin: boolean }) =>
    apiFetch<AdminEventView>(`/api/admin/events/${id}`, { method: 'PATCH', body: jsonBody({ hiddenByAdmin }) }),
  )
}

export function useChangeRole() {
  return useAdminMutation(({ id, role }: { id: string; role: Role }) =>
    apiFetch<AdminUserView>(`/api/admin/users/${id}/role`, { method: 'PATCH', body: jsonBody({ role }) }),
  )
}
