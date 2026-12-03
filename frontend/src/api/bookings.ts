import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiFetch } from './client.ts'
import { jsonBody, withQuery } from './query.ts'
import type { BookingResponse, BookingScope, BookingSummary, PageResponse } from './types.ts'

/** Бронирования покупателя (раздел 5). */

export function createBooking(input: { performanceId: string; seatIds: string[] }): Promise<BookingResponse> {
  return apiFetch<BookingResponse>('/api/bookings', { method: 'POST', body: jsonBody(input) })
}

export const bookingKey = (reference: string) => ['booking', reference] as const

export function useBookings(scope: BookingScope, page: number) {
  return useQuery({
    queryKey: ['bookings', scope, page],
    queryFn: () => apiFetch<PageResponse<BookingSummary>>(withQuery('/api/bookings', { scope, page })),
  })
}

export function useBooking(reference: string) {
  return useQuery({
    queryKey: bookingKey(reference),
    queryFn: () => apiFetch<BookingResponse>(`/api/bookings/${encodeURIComponent(reference)}`),
  })
}

export function useCreateBooking() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: createBooking,
    onSuccess: (booking) => {
      queryClient.setQueryData(bookingKey(booking.reference), booking)
      void queryClient.invalidateQueries({ queryKey: ['bookings'] })
      void queryClient.invalidateQueries({ queryKey: ['performance', booking.performanceId] })
    },
  })
}

export function useCancelBooking() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (reference: string) =>
      apiFetch<BookingResponse>(`/api/bookings/${encodeURIComponent(reference)}/cancel`, { method: 'POST' }),
    onSuccess: (booking) => {
      queryClient.setQueryData(bookingKey(booking.reference), booking)
      void queryClient.invalidateQueries({ queryKey: ['bookings'] })
      void queryClient.invalidateQueries({ queryKey: ['performance', booking.performanceId] })
    },
  })
}
