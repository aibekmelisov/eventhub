import { useRef, useState, type SubmitEvent } from 'react'
import { Link, useParams } from 'react-router'
import { formErrors, NO_FORM_ERRORS } from '../api/formErrors.ts'
import {
  useCreatePerformance,
  useDeletePerformance,
  useOrganizerEvent,
  useOrganizerVenues,
  usePerformanceSales,
  useSetPrices,
  useUpdateEvent,
  useUpdatePerformance,
} from '../api/organizer.ts'
import {
  CATEGORY_LABELS,
  EVENT_CATEGORIES,
  isEventCategory,
  type OrganizerEventView,
  type OrganizerPerformanceView,
  type VenueSummary,
} from '../api/types.ts'
import { ConfirmButton } from '../components/ConfirmButton.tsx'
import { ErrorState } from '../components/ErrorState.tsx'
import { FormAlert } from '../components/FormAlert.tsx'
import { QueryState } from '../components/QueryState.tsx'
import { SelectField, TextAreaField, TextField } from '../components/fields.tsx'
import { card, linkClass, primaryButton, secondaryButton, table, td, th } from '../components/ui.ts'
import { useFocusFirstInvalid } from '../components/useFocusFirstInvalid.ts'
import { eventStatus } from '../lib/eventStatus.ts'
import { formatDateTime, formatMoney, formatTimestamp } from '../lib/format.ts'
import { formText } from '../lib/forms.ts'
import { utcToZonedInput, zonedInputToUtc } from '../lib/zonedTime.ts'

/** /organizer/events/:id — событие, публикация, показы, цены по зонам и продажи по показу (раздел 7). */
export function OrganizerEventPage() {
  const { id = '' } = useParams()
  const event = useOrganizerEvent(id)
  return (
    <QueryState query={event} notFound={{ title: 'Event not found', backTo: '/organizer', backLabel: 'Back to my events' }}>
      {(data) => (
        <section className="space-y-6">
          <title>{`${data.title} · Organizer · EventHub`}</title>
          <div>
            <p className="text-sm">
              <Link to="/organizer" className={linkClass}>
                My events
              </Link>
            </p>
            <h1 className="mt-1 text-2xl font-bold">{data.title}</h1>
            <p className="text-slate-600">{eventStatus(data)}</p>
          </div>
          <PublicationPanel event={data} />
          <EventDetailsForm key={data.title + data.category + data.description + data.imageUrl} event={data} />
          <section aria-labelledby="performances-heading" className="space-y-4">
            <h2 id="performances-heading" className="text-xl font-semibold">
              Performances
            </h2>
            {data.performances.length === 0 && <p className="text-slate-600">No performances yet.</p>}
            {data.performances.map((performance) => (
              <PerformanceCard key={performance.id} performance={performance} />
            ))}
            <AddPerformanceForm eventId={data.id} />
          </section>
        </section>
      )}
    </QueryState>
  )
}

function PublicationPanel({ event }: { event: OrganizerEventView }) {
  const update = useUpdateEvent(event.id)
  const errors = update.error ? formErrors(update.error, []) : NO_FORM_ERRORS
  return (
    <div className={card}>
      <h2 className="font-semibold">Publication</h2>
      <p className="mt-1 text-sm text-slate-600">
        {event.published
          ? 'Customers can find this event in the catalog.'
          : 'Draft: customers do not see it. To publish, add an upcoming performance and set prices for every zone.'}
      </p>
      {event.hiddenByAdmin && (
        <p className="mt-1 text-sm text-red-700">An administrator has hidden this event from customers.</p>
      )}
      <div className="mt-3 space-y-3">
        <FormAlert message={errors.form} requestId={errors.requestId} />
        <button
          type="button"
          className={event.published ? secondaryButton : primaryButton}
          disabled={update.isPending}
          onClick={() => update.mutate({ published: !event.published })}
        >
          {event.published ? 'Unpublish' : 'Publish'}
        </button>
      </div>
    </div>
  )
}

const EVENT_FIELDS = ['title', 'category', 'description', 'imageUrl'] as const

function EventDetailsForm({ event }: { event: OrganizerEventView }) {
  const update = useUpdateEvent(event.id)
  const formRef = useRef<HTMLFormElement>(null)
  useFocusFirstInvalid(formRef, update.error, EVENT_FIELDS)
  const errors = update.error ? formErrors(update.error, EVENT_FIELDS) : NO_FORM_ERRORS

  function handleSubmit(submit: SubmitEvent<HTMLFormElement>) {
    submit.preventDefault()
    const data = new FormData(submit.currentTarget)
    const category = formText(data, 'category')
    update.mutate({
      title: formText(data, 'title'),
      category: isEventCategory(category) ? category : event.category,
      // Пустая строка стирает описание и картинку (EventPatch на сервере).
      description: formText(data, 'description'),
      imageUrl: formText(data, 'imageUrl').trim(),
    })
  }

  return (
    <form ref={formRef} onSubmit={handleSubmit} noValidate className={card}>
      <h2 className="font-semibold">Details</h2>
      <div className="mt-4 grid gap-4 sm:grid-cols-2">
        <TextField label="Title" name="title" defaultValue={event.title} error={errors.fields.title} />
        <SelectField label="Category" name="category" defaultValue={event.category} error={errors.fields.category}>
          {EVENT_CATEGORIES.map((category) => (
            <option key={category} value={category}>
              {CATEGORY_LABELS[category]}
            </option>
          ))}
        </SelectField>
        <TextAreaField
          label="Description"
          name="description"
          defaultValue={event.description ?? ''}
          error={errors.fields.description}
          className="sm:col-span-2"
        />
        <TextField
          label="Image URL"
          name="imageUrl"
          type="url"
          placeholder="https://…"
          hint="Optional. Only https:// links."
          defaultValue={event.imageUrl ?? ''}
          error={errors.fields.imageUrl}
          className="sm:col-span-2"
        />
      </div>
      <div className="mt-4 flex flex-wrap items-center gap-4">
        <button type="submit" className={primaryButton} disabled={update.isPending}>
          {update.isPending ? 'Saving…' : 'Save details'}
        </button>
        {update.isSuccess && <span role="status" className="text-sm text-emerald-800">Saved.</span>}
      </div>
      <div className="mt-3">
        <FormAlert message={errors.form} requestId={errors.requestId} />
      </div>
    </form>
  )
}

function PerformanceCard({ performance }: { performance: OrganizerPerformanceView }) {
  const [showSales, setShowSales] = useState(false)
  const remove = useDeletePerformance()
  const removeErrors = remove.error ? formErrors(remove.error, []) : NO_FORM_ERRORS
  const when = formatDateTime(performance.startsAt, performance.venue.timezone)

  return (
    <article aria-label={`Performance ${when}`} className={card}>
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <h3 className="font-semibold">
            <time dateTime={performance.startsAt}>{when}</time>
          </h3>
          <p className="text-sm text-slate-600">
            {performance.venue.name}, {performance.venue.city} · local time ({performance.venue.timezone})
          </p>
        </div>
        <p className="text-sm">
          <span className="font-semibold">{performance.ticketsSold}</span> tickets sold
        </p>
      </div>

      <PricesForm
        key={performance.zones.map((zone) => `${zone.zoneId}:${zone.priceCents}`).join(',')}
        performance={performance}
      />

      {performance.hasTickets ? (
        <p className="mt-4 text-sm text-slate-600">
          This performance has tickets, so its time and venue cannot be changed and it cannot be deleted.
        </p>
      ) : (
        <>
          <RescheduleForm performance={performance} />
          <div className="mt-4 space-y-2">
            <FormAlert message={removeErrors.form} requestId={removeErrors.requestId} />
            <ConfirmButton
              label="Delete performance"
              question="Delete this performance?"
              confirmLabel="Yes, delete"
              pending={remove.isPending}
              onConfirm={() => remove.mutate(performance.id)}
            />
          </div>
        </>
      )}

      <div className="mt-4 border-t border-slate-100 pt-4">
        <button type="button" className={secondaryButton} aria-expanded={showSales} onClick={() => setShowSales(!showSales)}>
          {showSales ? 'Hide sales' : 'Show sales'}
        </button>
        {showSales && <SalesTable performanceId={performance.id} />}
      </div>
    </article>
  )
}

function PricesForm({ performance }: { performance: OrganizerPerformanceView }) {
  const setPrices = useSetPrices()
  const [inputError, setInputError] = useState<string>()
  const errors = setPrices.error ? formErrors(setPrices.error, []) : NO_FORM_ERRORS

  function handleSubmit(submit: SubmitEvent<HTMLFormElement>) {
    submit.preventDefault()
    const data = new FormData(submit.currentTarget)
    const prices: { zoneId: string; priceCents: number }[] = []
    for (const zone of performance.zones) {
      const value = formText(data, zone.zoneId).trim()
      if (value === '') continue
      const euros = Number(value)
      if (!Number.isFinite(euros) || euros < 0) {
        setInputError(`Enter a price of 0 or more for ${zone.name}.`)
        return
      }
      // Деньги — в центах, как в API: 35.5 € → 3550.
      prices.push({ zoneId: zone.zoneId, priceCents: Math.round(euros * 100) })
    }
    if (prices.length === 0) {
      setInputError('Enter at least one price.')
      return
    }
    setInputError(undefined)
    setPrices.mutate({ id: performance.id, prices })
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="mt-4">
      <fieldset>
        <legend className="text-sm font-semibold">Prices by zone, EUR</legend>
        <div className="mt-2 flex flex-wrap items-end gap-3">
          {performance.zones.map((zone) => (
            <TextField
              key={zone.zoneId}
              label={zone.name}
              name={zone.zoneId}
              type="number"
              inputMode="decimal"
              min={0}
              step="0.01"
              placeholder="Not set"
              defaultValue={zone.priceCents == null ? '' : String(zone.priceCents / 100)}
              className="w-32"
            />
          ))}
          <button type="submit" className={secondaryButton} disabled={setPrices.isPending}>
            {setPrices.isPending ? 'Saving…' : 'Save prices'}
          </button>
        </div>
      </fieldset>
      <p className="mt-1 text-xs text-slate-500">Changing a price does not affect tickets already sold.</p>
      <div className="mt-2">
        <FormAlert message={inputError ?? errors.form} requestId={errors.requestId} />
      </div>
    </form>
  )
}

function VenueOptions({ venues }: { venues: VenueSummary[] }) {
  return (
    <>
      {venues.map((venue) => (
        <option key={venue.id} value={venue.id}>
          {venue.name}, {venue.city} ({venue.timezone})
        </option>
      ))}
    </>
  )
}

function RescheduleForm({ performance }: { performance: OrganizerPerformanceView }) {
  const venues = useOrganizerVenues()
  const update = useUpdatePerformance()
  const [venueId, setVenueId] = useState(performance.venue.id)
  const [inputError, setInputError] = useState<string>()
  const errors = update.error ? formErrors(update.error, ['startsAt', 'venueId']) : NO_FORM_ERRORS
  const venueList = venues.data ?? [performance.venue]
  const timezone = venueList.find((venue) => venue.id === venueId)?.timezone ?? performance.venue.timezone

  function handleSubmit(submit: SubmitEvent<HTMLFormElement>) {
    submit.preventDefault()
    const data = new FormData(submit.currentTarget)
    // Время введено в поясе выбранного зала, сервер ждёт UTC.
    const startsAt = zonedInputToUtc(formText(data, 'startsAt'), timezone)
    if (!startsAt) {
      setInputError('Enter the date and time.')
      return
    }
    setInputError(undefined)
    update.mutate({ id: performance.id, venueId, startsAt })
  }

  return (
    <form onSubmit={handleSubmit} noValidate className="mt-4">
      <fieldset>
        <legend className="text-sm font-semibold">Time and venue</legend>
        <div className="mt-2 grid gap-3 sm:grid-cols-[1fr_14rem_auto] sm:items-start">
          <SelectField label="Venue" name="venueId" value={venueId} onChange={(change) => setVenueId(change.target.value)} error={errors.fields.venueId}>
            <VenueOptions venues={venueList} />
          </SelectField>
          <TextField
            label="Starts at"
            name="startsAt"
            type="datetime-local"
            defaultValue={utcToZonedInput(performance.startsAt, performance.venue.timezone)}
            hint={`Local time in ${timezone}`}
            error={inputError ?? errors.fields.startsAt}
          />
          <button type="submit" className={`${secondaryButton} sm:mt-6`} disabled={update.isPending}>
            {update.isPending ? 'Saving…' : 'Save'}
          </button>
        </div>
      </fieldset>
      <div className="mt-2">
        <FormAlert message={errors.form} requestId={errors.requestId} />
      </div>
    </form>
  )
}

function AddPerformanceForm({ eventId }: { eventId: string }) {
  const venues = useOrganizerVenues()
  const create = useCreatePerformance(eventId)
  const [venueId, setVenueId] = useState('')
  const [inputError, setInputError] = useState<string>()
  const formRef = useRef<HTMLFormElement>(null)
  const errors = create.error ? formErrors(create.error, ['venueId', 'startsAt']) : NO_FORM_ERRORS
  const chosen = venues.data?.find((venue) => venue.id === venueId)

  function handleSubmit(submit: SubmitEvent<HTMLFormElement>) {
    submit.preventDefault()
    const data = new FormData(submit.currentTarget)
    if (!chosen) {
      setInputError('Choose a venue.')
      return
    }
    const startsAt = zonedInputToUtc(formText(data, 'startsAt'), chosen.timezone)
    if (!startsAt) {
      setInputError('Enter the date and time.')
      return
    }
    setInputError(undefined)
    create.mutate({ venueId: chosen.id, startsAt }, { onSuccess: () => formRef.current?.reset() })
  }

  if (venues.isError) {
    return <ErrorState error={venues.error} onRetry={() => void venues.refetch()} />
  }

  return (
    <form ref={formRef} onSubmit={handleSubmit} noValidate className={card}>
      <h3 className="font-semibold">Add a performance</h3>
      <div className="mt-3 grid gap-3 sm:grid-cols-[1fr_14rem_auto] sm:items-start">
        <SelectField
          label="Venue"
          name="venueId"
          value={venueId}
          onChange={(change) => setVenueId(change.target.value)}
          error={errors.fields.venueId}
        >
          <option value="">Choose a venue</option>
          <VenueOptions venues={venues.data ?? []} />
        </SelectField>
        <TextField
          label="Starts at"
          name="startsAt"
          type="datetime-local"
          hint={chosen ? `Local time in ${chosen.timezone}` : "In the venue's local time"}
          error={errors.fields.startsAt}
        />
        <button type="submit" className={`${primaryButton} sm:mt-6`} disabled={create.isPending}>
          {create.isPending ? 'Adding…' : 'Add'}
        </button>
      </div>
      <p className="mt-2 text-xs text-slate-500">After adding, set a price for every zone.</p>
      <div className="mt-2">
        <FormAlert message={inputError ?? errors.form} requestId={errors.requestId} />
      </div>
    </form>
  )
}

function SalesTable({ performanceId }: { performanceId: string }) {
  const sales = usePerformanceSales(performanceId, true)
  if (sales.isPending) {
    return <p className="mt-3 text-sm text-slate-600">Loading sales…</p>
  }
  if (sales.isError) {
    return <ErrorState error={sales.error} onRetry={() => void sales.refetch()} />
  }
  const data = sales.data
  return (
    <div className="mt-3">
      <p className="text-sm">
        Sold: <strong>{data.ticketsSold}</strong> · Revenue: <strong>{formatMoney(data.revenueCents)}</strong>
      </p>
      {data.bookings.length === 0 ? (
        <p className="mt-2 text-sm text-slate-600">No bookings yet.</p>
      ) : (
        <div className="mt-2 overflow-x-auto">
          <table className={table}>
            <thead>
              <tr>
                <th className={th}>Booking</th>
                <th className={th}>Customer</th>
                <th className={th}>Seats</th>
                <th className={th}>Total</th>
                <th className={th}>Status</th>
                <th className={th}>Booked</th>
              </tr>
            </thead>
            <tbody>
              {data.bookings.map((sale) => (
                <tr key={sale.reference}>
                  <td className={td}>{sale.reference}</td>
                  <td className={td}>{sale.customerName}</td>
                  <td className={td}>{sale.seats.map((seat) => `${seat.row}${seat.number}`).join(', ')}</td>
                  <td className={td}>{formatMoney(sale.totalCents)}</td>
                  <td className={td}>{sale.status === 'CANCELLED' ? 'Cancelled' : 'Confirmed'}</td>
                  <td className={td}>{formatTimestamp(sale.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}
