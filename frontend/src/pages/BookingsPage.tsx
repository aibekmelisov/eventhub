import { Link, useSearchParams } from 'react-router'
import { useBookings } from '../api/bookings.ts'
import { BOOKING_SCOPES, type BookingScope } from '../api/types.ts'
import { ErrorState } from '../components/ErrorState.tsx'
import { Loading } from '../components/Loading.tsx'
import { Pagination } from '../components/Pagination.tsx'
import { pageFrom, pageHref } from '../lib/pages.ts'
import { formatDateTime, formatMoney } from '../lib/format.ts'

const TAB_LABELS: Record<BookingScope, string> = { upcoming: 'Upcoming', past: 'Past', cancelled: 'Cancelled' }

const EMPTY: Record<BookingScope, string> = {
  upcoming: 'You have no upcoming bookings.',
  past: 'You have no past bookings.',
  cancelled: 'You have no cancelled bookings.',
}

/** /bookings — «Мои бронирования»: вкладки Upcoming, Past, Cancelled; вкладка и страница — в адресе. */
export function BookingsPage() {
  const [params] = useSearchParams()
  const rawScope = params.get('scope') ?? 'upcoming'
  const scope: BookingScope = (BOOKING_SCOPES as readonly string[]).includes(rawScope) ? (rawScope as BookingScope) : 'upcoming'
  const page = pageFrom(params)
  const bookings = useBookings(scope, page)

  return (
    <section>
      <title>My bookings · EventHub</title>
      <h1 className="text-2xl font-bold">My bookings</h1>
      <nav aria-label="Booking tabs" className="mt-6 flex gap-2 border-b border-slate-200">
        {BOOKING_SCOPES.map((tab) => (
          <Link
            key={tab}
            to={tab === 'upcoming' ? '/bookings' : `/bookings?scope=${tab}`}
            aria-current={tab === scope ? 'page' : undefined}
            className={`-mb-px border-b-2 px-3 py-2 text-sm font-medium ${
              tab === scope ? 'border-slate-900 text-slate-900' : 'border-transparent text-slate-600 hover:text-slate-900'
            }`}
          >
            {TAB_LABELS[tab]}
          </Link>
        ))}
      </nav>

      <div className="mt-6">
        {bookings.isPending ? (
          <Loading label="Loading bookings…" />
        ) : bookings.isError ? (
          <ErrorState error={bookings.error} onRetry={() => void bookings.refetch()} />
        ) : bookings.data.items.length === 0 ? (
          <p className="rounded-lg border border-dashed border-slate-300 bg-white p-8 text-center">
            {EMPTY[scope]}{' '}
            <Link to="/events" className="font-medium underline">
              Find events
            </Link>
          </p>
        ) : (
          <>
            <ul className="space-y-3">
              {bookings.data.items.map((booking) => (
                <li
                  key={booking.reference}
                  className="relative flex flex-wrap items-center justify-between gap-3 rounded-lg border border-slate-200 bg-white p-4 shadow-sm focus-within:ring-2 focus-within:ring-slate-900 hover:border-slate-400"
                >
                  <div>
                    <h2 className="font-semibold">
                      <Link to={`/bookings/${booking.reference}`} className="after:absolute after:inset-0 focus:outline-none">
                        {booking.event.title}
                      </Link>
                    </h2>
                    <p className="text-sm text-slate-700">
                      <time dateTime={booking.startsAt}>{formatDateTime(booking.startsAt, booking.venue.timezone)}</time>
                      {' · '}
                      {booking.venue.name}, {booking.venue.city}
                    </p>
                    <p className="text-sm text-slate-500">
                      Booking {booking.reference} · {booking.ticketCount} {booking.ticketCount === 1 ? 'ticket' : 'tickets'}
                    </p>
                  </div>
                  <div className="text-right">
                    <p className="font-semibold">{formatMoney(booking.totalCents)}</p>
                    {booking.status === 'CANCELLED' && <p className="text-sm text-red-700">Cancelled</p>}
                  </div>
                </li>
              ))}
            </ul>
            <Pagination
              page={page}
              totalPages={Math.ceil(bookings.data.total / bookings.data.limit)}
              hrefFor={(target) => pageHref('/bookings', params, target)}
            />
          </>
        )}
      </div>
    </section>
  )
}
