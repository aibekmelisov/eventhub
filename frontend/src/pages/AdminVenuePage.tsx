import { useRef, useState, type SubmitEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router'
import { useAddSeats, useAddZone, useAdminVenue, useDeleteSeat, useDeleteVenue, useUpdateVenue } from '../api/admin.ts'
import { formErrors, NO_FORM_ERRORS } from '../api/formErrors.ts'
import type { AdminVenueView, AdminZoneView } from '../api/types.ts'
import { ConfirmButton } from '../components/ConfirmButton.tsx'
import { FormAlert } from '../components/FormAlert.tsx'
import { QueryState } from '../components/QueryState.tsx'
import { TextField } from '../components/fields.tsx'
import { card, linkClass, primaryButton, secondaryButton } from '../components/ui.ts'
import { useFocusFirstInvalid } from '../components/useFocusFirstInvalid.ts'
import { TIMEZONES_LIST_ID, TimezoneOptions } from '../features/admin/TimezoneOptions.tsx'
import { formText } from '../lib/forms.ts'

const VENUE_FIELDS = ['name', 'city', 'address', 'timezone'] as const

/** /admin/venues/:id — редактор зала: поля, зоны и места, удаление (раздел 7). */
export function AdminVenuePage() {
  const { id = '' } = useParams()
  const venue = useAdminVenue(id)
  return (
    <QueryState query={venue} notFound={{ title: 'Venue not found', backTo: '/admin/venues', backLabel: 'Back to venues' }}>
      {(data) => (
        <section className="space-y-6">
          <title>{`${data.name} · Admin · EventHub`}</title>
          <div>
            <p className="text-sm">
              <Link to="/admin/venues" className={linkClass}>
                Venues
              </Link>
            </p>
            <h1 className="mt-1 text-2xl font-bold">{data.name}</h1>
          </div>
          <VenueForm key={[data.name, data.city, data.address, data.timezone].join('|')} venue={data} />
          <section aria-labelledby="zones-heading" className="space-y-4">
            <h2 id="zones-heading" className="text-xl font-semibold">
              Zones and seats
            </h2>
            {data.zones.length === 0 && <p className="text-slate-600">No zones yet.</p>}
            {data.zones.map((zone) => (
              <ZoneCard key={zone.id} zone={zone} />
            ))}
            <AddZoneForm venueId={data.id} />
          </section>
          <DeleteVenue venue={data} />
        </section>
      )}
    </QueryState>
  )
}

function VenueForm({ venue }: { venue: AdminVenueView }) {
  const update = useUpdateVenue(venue.id)
  const formRef = useRef<HTMLFormElement>(null)
  useFocusFirstInvalid(formRef, update.error, VENUE_FIELDS)
  const errors = update.error ? formErrors(update.error, VENUE_FIELDS) : NO_FORM_ERRORS

  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    update.mutate({
      name: formText(data, 'name'),
      city: formText(data, 'city'),
      address: formText(data, 'address'),
      timezone: formText(data, 'timezone').trim(),
    })
  }

  return (
    <form ref={formRef} onSubmit={handleSubmit} noValidate className={card}>
      <h2 className="font-semibold">Details</h2>
      <div className="mt-4 grid gap-4 sm:grid-cols-2">
        <TextField label="Name" name="name" defaultValue={venue.name} error={errors.fields.name} />
        <TextField label="City" name="city" defaultValue={venue.city} error={errors.fields.city} />
        <TextField label="Address" name="address" defaultValue={venue.address} error={errors.fields.address} />
        <TextField
          label="Time zone"
          name="timezone"
          list={TIMEZONES_LIST_ID}
          defaultValue={venue.timezone}
          error={errors.fields.timezone}
        />
      </div>
      <TimezoneOptions />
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

function ZoneCard({ zone }: { zone: AdminZoneView }) {
  const removeSeat = useDeleteSeat()
  const removeErrors = removeSeat.error ? formErrors(removeSeat.error, []) : NO_FORM_ERRORS
  const rows = new Map<string, AdminZoneView['seats']>()
  for (const seat of zone.seats) {
    rows.set(seat.row, [...(rows.get(seat.row) ?? []), seat])
  }

  return (
    <article aria-labelledby={`zone-${zone.id}`} className={card}>
      <h3 id={`zone-${zone.id}`} className="font-semibold">
        {zone.name} <span className="font-normal text-slate-600">· order {zone.sortOrder} · {zone.seats.length} seats</span>
      </h3>
      {zone.seats.length === 0 ? (
        <p className="mt-2 text-sm text-slate-600">No seats yet.</p>
      ) : (
        <div className="mt-3 space-y-2 overflow-x-auto">
          {[...rows.entries()].map(([row, seats]) => (
            <div key={row} className="flex items-center gap-1.5">
              <span className="w-8 shrink-0 text-xs font-semibold text-slate-500">Row {row}</span>
              {seats
                .sort((a, b) => a.number - b.number)
                .map((seat) => (
                  <span key={seat.id} className="inline-flex shrink-0 items-center rounded border border-slate-300 text-xs">
                    <span className="px-1.5 py-1">
                      {seat.row}
                      {seat.number}
                    </span>
                    {/* Место с билетами удалить нельзя (409 HAS_TICKETS); кнопки тогда нет. */}
                    {!seat.hasTickets && (
                      <button
                        type="button"
                        aria-label={`Delete seat ${seat.row}${seat.number}`}
                        disabled={removeSeat.isPending}
                        onClick={() => removeSeat.mutate(seat.id)}
                        className="border-l border-slate-300 px-1.5 py-1 text-red-700 hover:bg-red-50"
                      >
                        ×
                      </button>
                    )}
                  </span>
                ))}
            </div>
          ))}
        </div>
      )}
      <div className="mt-2">
        <FormAlert message={removeErrors.form} requestId={removeErrors.requestId} />
      </div>
      <AddSeatsForm zoneId={zone.id} />
    </article>
  )
}

function AddSeatsForm({ zoneId }: { zoneId: string }) {
  const addSeats = useAddSeats()
  const [inputError, setInputError] = useState<string>()
  const formRef = useRef<HTMLFormElement>(null)
  const errors = addSeats.error ? formErrors(addSeats.error, []) : NO_FORM_ERRORS

  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    const row = formText(data, 'row').trim()
    const from = Number(formText(data, 'from'))
    const to = Number(formText(data, 'to') || formText(data, 'from'))
    if (!row || !Number.isInteger(from) || !Number.isInteger(to) || from < 1 || to < from || to - from >= 1000) {
      setInputError('Enter a row and seat numbers from 1, with "to" not less than "from" (up to 1000 seats).')
      return
    }
    setInputError(undefined)
    const seats = Array.from({ length: to - from + 1 }, (_, index) => ({ row, number: from + index }))
    addSeats.mutate({ zoneId, seats }, { onSuccess: () => formRef.current?.reset() })
  }

  return (
    <form ref={formRef} onSubmit={handleSubmit} noValidate className="mt-4 border-t border-slate-100 pt-4">
      <fieldset>
        <legend className="text-sm font-semibold">Add seats</legend>
        <div className="mt-2 flex flex-wrap items-end gap-3">
          <TextField label="Row" name="row" className="w-20" />
          <TextField label="From seat" name="from" type="number" min={1} className="w-28" />
          <TextField label="To seat" name="to" type="number" min={1} className="w-28" />
          <button type="submit" className={secondaryButton} disabled={addSeats.isPending}>
            {addSeats.isPending ? 'Adding…' : 'Add seats'}
          </button>
        </div>
      </fieldset>
      <div className="mt-2">
        <FormAlert message={inputError ?? errors.form} requestId={errors.requestId} />
      </div>
    </form>
  )
}

function AddZoneForm({ venueId }: { venueId: string }) {
  const addZone = useAddZone(venueId)
  const formRef = useRef<HTMLFormElement>(null)
  const errors = addZone.error ? formErrors(addZone.error, ['name', 'sortOrder']) : NO_FORM_ERRORS

  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    addZone.mutate(
      { name: formText(data, 'name'), sortOrder: Number(formText(data, 'sortOrder') || 0) },
      { onSuccess: () => formRef.current?.reset() },
    )
  }

  return (
    <form ref={formRef} onSubmit={handleSubmit} noValidate className={card}>
      <h3 className="font-semibold">Add a zone</h3>
      <div className="mt-3 flex flex-wrap items-start gap-3">
        <TextField label="Name" name="name" placeholder="Stalls" error={errors.fields.name} />
        <TextField
          label="Order on the map"
          name="sortOrder"
          type="number"
          min={0}
          defaultValue="0"
          error={errors.fields.sortOrder}
          className="w-36"
        />
        <button type="submit" className={`${primaryButton} mt-6`} disabled={addZone.isPending}>
          {addZone.isPending ? 'Adding…' : 'Add zone'}
        </button>
      </div>
      <div className="mt-2">
        <FormAlert message={errors.form} requestId={errors.requestId} />
      </div>
    </form>
  )
}

function DeleteVenue({ venue }: { venue: AdminVenueView }) {
  const navigate = useNavigate()
  const remove = useDeleteVenue()
  const errors = remove.error ? formErrors(remove.error, []) : NO_FORM_ERRORS
  return (
    <div className={card}>
      <h2 className="font-semibold">Delete venue</h2>
      <p className="mt-1 text-sm text-slate-600">
        {venue.hasTickets
          ? 'This venue has tickets, so it cannot be deleted.'
          : 'Deletes the venue with its zones, seats and performances.'}
      </p>
      <div className="mt-3 space-y-3">
        <FormAlert message={errors.form} requestId={errors.requestId} />
        <ConfirmButton
          label="Delete venue"
          question={`Delete ${venue.name}?`}
          confirmLabel="Yes, delete"
          disabled={venue.hasTickets}
          pending={remove.isPending}
          onConfirm={() => remove.mutate(venue.id, { onSuccess: () => navigate('/admin/venues', { replace: true }) })}
        />
      </div>
    </div>
  )
}
