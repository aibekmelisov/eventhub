import { Link, useLocation, useParams } from 'react-router'
import { useBooking, useCancelBooking } from '../api/bookings.ts'
import { formErrors } from '../api/formErrors.ts'
import { ConfirmButton } from '../components/ConfirmButton.tsx'
import { FormAlert } from '../components/FormAlert.tsx'
import { QueryState } from '../components/QueryState.tsx'
import { card, linkClass } from '../components/ui.ts'
import { formatDateTime, formatMoney, formatTimestamp, hasStarted } from '../lib/format.ts'

/** /bookings/:reference — билеты брони и отмена, пока показ не начался (раздел 7). Чужая бронь — 404. */
export function BookingPage() {
  const { reference = '' } = useParams()
  const location = useLocation()
  const booking = useBooking(reference)
  const cancel = useCancelBooking()
  const justBooked =
    typeof location.state === 'object' && location.state !== null && 'justBooked' in location.state

  return (
    <QueryState
      query={booking}
      notFound={{ title: 'Booking not found', backTo: '/bookings', backLabel: 'Back to my bookings' }}
    >
      {(data) => {
        const cancellable = data.status === 'CONFIRMED' && !hasStarted(data.startsAt)
        const cancelError = cancel.error ? formErrors(cancel.error, []) : undefined
        return (
          <section className="mx-auto max-w-2xl">
            <title>{`Booking ${data.reference} · EventHub`}</title>
            <p className="text-sm">
              <Link to="/bookings" className={linkClass}>
                My bookings
              </Link>
            </p>
            {justBooked && data.status === 'CONFIRMED' && (
              <div role="status" className="mt-4 rounded-md border border-emerald-300 bg-emerald-50 px-3 py-2 text-emerald-900">
                Booking confirmed. Your reference is <strong>{data.reference}</strong>.
              </div>
            )}
            <h1 className="mt-2 text-2xl font-bold">Booking {data.reference}</h1>
            <p className={data.status === 'CANCELLED' ? 'font-medium text-red-700' : 'font-medium text-emerald-800'}>
              {data.status === 'CANCELLED'
                ? `Cancelled${data.cancelledAt ? ` on ${formatTimestamp(data.cancelledAt)}` : ''}`
                : 'Confirmed'}
            </p>

            <div className={`mt-6 ${card}`}>
              <h2 className="text-lg font-semibold">
                <Link to={`/events/${data.event.id}`} className="hover:underline">
                  {data.event.title}
                </Link>
              </h2>
              <p>
                <time dateTime={data.startsAt}>{formatDateTime(data.startsAt, data.venue.timezone)}</time>
              </p>
              <p className="text-sm text-slate-600">
                {data.venue.name}, {data.venue.address}, {data.venue.city}
              </p>
              <table className="mt-4 w-full text-sm">
                <caption className="sr-only">Tickets</caption>
                <thead>
                  <tr className="text-left text-slate-600">
                    <th className="py-1 font-semibold">Row</th>
                    <th className="py-1 font-semibold">Seat</th>
                    <th className="py-1 font-semibold">Zone</th>
                    <th className="py-1 text-right font-semibold">Price</th>
                  </tr>
                </thead>
                <tbody>
                  {data.tickets.map((ticket) => (
                    <tr key={ticket.id} className="border-t border-slate-100">
                      <td className="py-1">{ticket.row}</td>
                      <td className="py-1">{ticket.number}</td>
                      <td className="py-1">{ticket.zone}</td>
                      <td className="py-1 text-right">{formatMoney(ticket.priceCents)}</td>
                    </tr>
                  ))}
                </tbody>
                <tfoot>
                  <tr className="border-t border-slate-300 font-semibold">
                    <td className="py-2" colSpan={3}>
                      Total
                    </td>
                    <td className="py-2 text-right">{formatMoney(data.totalCents)}</td>
                  </tr>
                </tfoot>
              </table>
              <p className="mt-2 text-xs text-slate-500">Booked on {formatTimestamp(data.createdAt)}</p>
            </div>

            {cancellable && (
              <div className="mt-6 space-y-3">
                <FormAlert message={cancelError?.form} requestId={cancelError?.requestId} />
                <ConfirmButton
                  label="Cancel booking"
                  question="Cancel this booking? The seats will be released."
                  confirmLabel={cancel.isPending ? 'Cancelling…' : 'Yes, cancel'}
                  pending={cancel.isPending}
                  onConfirm={() => cancel.mutate(data.reference)}
                />
              </div>
            )}
          </section>
        )
      }}
    </QueryState>
  )
}
