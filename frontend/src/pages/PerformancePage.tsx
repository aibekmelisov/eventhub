import { Link, useLocation, useNavigate, useParams } from 'react-router'
import { useMe } from '../api/auth.ts'
import { usePerformance, useSeats } from '../api/performances.ts'
import { ErrorState } from '../components/ErrorState.tsx'
import { QueryState } from '../components/QueryState.tsx'
import { linkClass } from '../components/ui.ts'
import { SeatPicker } from '../features/booking/SeatPicker.tsx'
import { readSeatMapState, type CheckoutState } from '../features/booking/seats.ts'
import { formatDateTime, hasStarted } from '../lib/format.ts'
import { Loading } from '../components/Loading.tsx'

/** /performances/:id — карта мест по зонам, цены, время в поясе зала, панель выбора с итогом (раздел 7). */
export function PerformancePage() {
  const { id = '' } = useParams()
  const location = useLocation()
  const navigate = useNavigate()
  const me = useMe()
  const performance = usePerformance(id)
  const seats = useSeats(id)
  const mapState = readSeatMapState(location.state)

  return (
    <QueryState
      query={performance}
      notFound={{ title: 'Performance not found', backTo: '/events', backLabel: 'Back to events' }}
    >
      {(data) => {
        const started = mapState.started || hasStarted(data.startsAt)
        const when = formatDateTime(data.startsAt, data.venue.timezone)
        // Гость может выбрать места: оформление попросит войти. Организатор и администратор не бронируют.
        const blocked =
          me.data && me.data.role !== 'CUSTOMER' ? 'Only customer accounts can book seats.' : undefined

        function goToCheckout(seatIds: string[]) {
          const state: CheckoutState = { seatIds }
          navigate(`/performances/${id}/checkout`, { state })
        }

        return (
          <section>
            <title>{`${data.event.title}, ${when} · EventHub`}</title>
            <p className="text-sm">
              <Link to={`/events/${data.event.id}`} className={linkClass}>
                {data.event.title}
              </Link>
            </p>
            <h1 className="mt-1 text-2xl font-bold">
              <time dateTime={data.startsAt}>{when}</time>
            </h1>
            <p className="mt-1 text-slate-600">
              {data.venue.name}, {data.venue.address}, {data.venue.city}{' '}
              <span className="text-sm">(local time, {data.venue.timezone})</span>
            </p>

            {mapState.notice && (
              <div role="alert" className="mt-4 rounded-md border border-amber-300 bg-amber-50 px-3 py-2 text-amber-900">
                {mapState.notice}
              </div>
            )}
            {started && (
              <p role="status" className="mt-4 rounded-md border border-slate-300 bg-slate-100 px-3 py-2 text-slate-700">
                This performance has already started. Booking is closed.
              </p>
            )}

            <div className="mt-6">
              {seats.isPending ? (
                <Loading label="Loading the seat map…" />
              ) : seats.isError ? (
                <ErrorState error={seats.error} onRetry={() => void seats.refetch()} />
              ) : (
                <SeatPicker
                  // Новый переход на карту (например, возврат после 409) — новый начальный выбор.
                  key={location.key}
                  performance={data}
                  seats={seats.data}
                  initialSelectedIds={mapState.selectedSeatIds}
                  readOnly={started}
                  bookingBlockedReason={blocked}
                  onContinue={goToCheckout}
                />
              )}
            </div>
          </section>
        )
      }}
    </QueryState>
  )
}
