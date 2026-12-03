import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate, useParams } from 'react-router'
import { useCreateBooking } from '../api/bookings.ts'
import { ApiError } from '../api/client.ts'
import { formErrors } from '../api/formErrors.ts'
import { seatsKey, usePerformance, useSeats } from '../api/performances.ts'
import { FormAlert } from '../components/FormAlert.tsx'
import { QueryState } from '../components/QueryState.tsx'
import { card, linkClass, primaryButton } from '../components/ui.ts'
import {
  readCheckoutState,
  seatName,
  takenMessage,
  type SeatMapState,
} from '../features/booking/seats.ts'
import { formatDateTime, formatMoney } from '../lib/format.ts'

/**
 * /performances/:id/checkout — сводка и Confirm (раздел 7). Места приходят через state роутера с карты;
 * без них (прямая ссылка, перезагрузка после входа) — назад на карту.
 */
export function CheckoutPage() {
  const { id = '' } = useParams()
  const location = useLocation()
  const checkout = readCheckoutState(location.state)
  if (!checkout) {
    return <Navigate to={`/performances/${id}`} replace />
  }
  return <Checkout performanceId={id} seatIds={checkout.seatIds} />
}

function Checkout({ performanceId, seatIds }: { performanceId: string; seatIds: string[] }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const performance = usePerformance(performanceId)
  const seats = useSeats(performanceId)
  const booking = useCreateBooking()
  const [started, setStarted] = useState(false)
  const mapUrl = `/performances/${performanceId}`

  function confirm() {
    booking.mutate(
      { performanceId, seatIds },
      {
        onSuccess: (created) => navigate(`/bookings/${created.reference}`, { replace: true, state: { justBooked: true } }),
        onError: (error) => {
          if (error instanceof ApiError && error.code === 'SEAT_UNAVAILABLE') {
            // 409: назад на карту; с выбора снимаются только места из details.unavailableSeatIds, остальные остаются.
            const taken = unavailableSeatIds(error.details)
            const names = (seats.data ?? []).filter((seat) => taken.includes(seat.id)).map(seatName)
            const state: SeatMapState = {
              selectedSeatIds: seatIds.filter((seatId) => !taken.includes(seatId)),
              notice: takenMessage(names),
            }
            void queryClient.invalidateQueries({ queryKey: seatsKey(performanceId) })
            navigate(mapUrl, { replace: true, state })
          } else if (error instanceof ApiError && error.code === 'PERFORMANCE_STARTED') {
            setStarted(true)
          }
        },
      },
    )
  }

  return (
    <QueryState
      query={performance}
      notFound={{ title: 'Performance not found', backTo: '/events', backLabel: 'Back to events' }}
    >
      {(data) => {
        const zoneById = new Map(data.zones.map((zone) => [zone.id, zone]))
        const seatById = new Map((seats.data ?? []).map((seat) => [seat.id, seat]))
        const lines = seatIds.map((seatId) => {
          const seat = seatById.get(seatId)
          const zone = seat ? zoneById.get(seat.zoneId) : undefined
          return { seatId, name: seat ? seatName(seat) : '…', zone: zone?.name ?? '', priceCents: zone?.priceCents ?? 0 }
        })
        const total = lines.reduce((sum, line) => sum + line.priceCents, 0)
        // 422 и 409 показываются отдельно; здесь — прочие ошибки: сбой, сеть, 422 EVENT_NOT_BOOKABLE.
        const otherError =
          booking.error && !(booking.error instanceof ApiError && ['SEAT_UNAVAILABLE', 'PERFORMANCE_STARTED'].includes(booking.error.code))
            ? formErrors(booking.error, [])
            : undefined

        return (
          <section className="mx-auto max-w-xl">
            <title>Checkout · EventHub</title>
            <h1 className="text-2xl font-bold">Checkout</h1>
            <div className={`mt-6 ${card}`}>
              <h2 className="text-lg font-semibold">{data.event.title}</h2>
              <p className="text-slate-700">
                <time dateTime={data.startsAt}>{formatDateTime(data.startsAt, data.venue.timezone)}</time>
              </p>
              <p className="text-sm text-slate-600">
                {data.venue.name}, {data.venue.city}
              </p>
              <table className="mt-4 w-full text-sm">
                <caption className="sr-only">Seats</caption>
                <thead>
                  <tr className="text-left text-slate-600">
                    <th className="py-1 font-semibold">Seat</th>
                    <th className="py-1 font-semibold">Zone</th>
                    <th className="py-1 text-right font-semibold">Price</th>
                  </tr>
                </thead>
                <tbody>
                  {lines.map((line) => (
                    <tr key={line.seatId} className="border-t border-slate-100">
                      <td className="py-1">{line.name}</td>
                      <td className="py-1">{line.zone}</td>
                      <td className="py-1 text-right">{formatMoney(line.priceCents)}</td>
                    </tr>
                  ))}
                </tbody>
                <tfoot>
                  <tr className="border-t border-slate-300 font-semibold">
                    <td className="py-2" colSpan={2}>
                      Total
                    </td>
                    <td className="py-2 text-right">{formatMoney(total)}</td>
                  </tr>
                </tfoot>
              </table>
            </div>

            <div className="mt-4 space-y-4">
              {started && (
                <div role="alert" className="rounded-md border border-slate-300 bg-slate-100 px-3 py-2 text-slate-800">
                  This performance has already started. Booking is closed.
                </div>
              )}
              <FormAlert message={otherError?.form} requestId={otherError?.requestId} />
              <div className="flex flex-wrap items-center gap-4">
                {/* Кнопка заблокирована до ответа сервера: двойной клик не создаст второй заказ (раздел 5). */}
                <button
                  type="button"
                  className={primaryButton}
                  disabled={booking.isPending || started || seats.isPending}
                  onClick={confirm}
                >
                  {booking.isPending ? 'Booking…' : 'Confirm'}
                </button>
                <Link
                  to={mapUrl}
                  state={started ? { started: true } : { selectedSeatIds: seatIds }}
                  className={linkClass}
                >
                  Back to the seat map
                </Link>
              </div>
            </div>
          </section>
        )
      }}
    </QueryState>
  )
}

function unavailableSeatIds(details: unknown): string[] {
  if (typeof details !== 'object' || details === null || !('unavailableSeatIds' in details)) {
    return []
  }
  const ids = details.unavailableSeatIds
  return Array.isArray(ids) ? ids.filter((value): value is string => typeof value === 'string') : []
}
