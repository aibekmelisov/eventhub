import { useRef, type SubmitEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { useAdminVenues, useCreateVenue } from '../api/admin.ts'
import { formErrors, NO_FORM_ERRORS } from '../api/formErrors.ts'
import { ErrorState } from '../components/ErrorState.tsx'
import { FormAlert } from '../components/FormAlert.tsx'
import { Loading } from '../components/Loading.tsx'
import { Pagination } from '../components/Pagination.tsx'
import { pageFrom, pageHref } from '../lib/pages.ts'
import { TextField } from '../components/fields.tsx'
import { card, primaryButton, table, td, th } from '../components/ui.ts'
import { useFocusFirstInvalid } from '../components/useFocusFirstInvalid.ts'
import { formText } from '../lib/forms.ts'
import { TIMEZONES_LIST_ID, TimezoneOptions } from '../features/admin/TimezoneOptions.tsx'

const FIELDS = ['name', 'city', 'address', 'timezone'] as const

/** /admin/venues — все залы и создание нового (раздел 7). */
export function AdminVenuesPage() {
  const [params] = useSearchParams()
  const page = pageFrom(params)
  const venues = useAdminVenues(page)

  return (
    <section>
      <title>Venues · Admin · EventHub</title>
      <h1 className="text-2xl font-bold">Venues</h1>
      <CreateVenueForm />
      <div className="mt-8">
        {venues.isPending ? (
          <Loading label="Loading venues…" />
        ) : venues.isError ? (
          <ErrorState error={venues.error} onRetry={() => void venues.refetch()} />
        ) : venues.data.items.length === 0 ? (
          <p className="text-slate-600">No venues yet.</p>
        ) : (
          <>
            <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
              <table className={table}>
                <thead>
                  <tr>
                    <th className={th}>Name</th>
                    <th className={th}>City</th>
                    <th className={th}>Time zone</th>
                    <th className={th}>Zones</th>
                    <th className={th}>Seats</th>
                  </tr>
                </thead>
                <tbody>
                  {venues.data.items.map((venue) => (
                    <tr key={venue.id}>
                      <td className={td}>
                        <Link to={`/admin/venues/${venue.id}`} className="font-medium underline">
                          {venue.name}
                        </Link>
                      </td>
                      <td className={td}>{venue.city}</td>
                      <td className={td}>{venue.timezone}</td>
                      <td className={td}>{venue.zones.length}</td>
                      <td className={td}>{venue.zones.reduce((sum, zone) => sum + zone.seats.length, 0)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination
              page={page}
              totalPages={Math.ceil(venues.data.total / venues.data.limit)}
              hrefFor={(target) => pageHref('/admin/venues', params, target)}
            />
          </>
        )}
      </div>
    </section>
  )
}

function CreateVenueForm() {
  const navigate = useNavigate()
  const create = useCreateVenue()
  const formRef = useRef<HTMLFormElement>(null)
  useFocusFirstInvalid(formRef, create.error, FIELDS)
  const errors = create.error ? formErrors(create.error, FIELDS) : NO_FORM_ERRORS

  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    create.mutate(
      {
        name: formText(data, 'name'),
        city: formText(data, 'city'),
        address: formText(data, 'address'),
        timezone: formText(data, 'timezone').trim(),
      },
      { onSuccess: (venue) => navigate(`/admin/venues/${venue.id}`) },
    )
  }

  return (
    <form ref={formRef} onSubmit={handleSubmit} noValidate className={`mt-6 ${card}`}>
      <h2 className="font-semibold">New venue</h2>
      <div className="mt-4 grid gap-4 sm:grid-cols-2">
        <TextField label="Name" name="name" error={errors.fields.name} />
        <TextField label="City" name="city" error={errors.fields.city} />
        <TextField label="Address" name="address" error={errors.fields.address} />
        <TextField
          label="Time zone"
          name="timezone"
          list={TIMEZONES_LIST_ID}
          placeholder="Asia/Bishkek"
          hint="IANA time zone, for example Asia/Bishkek or Asia/Almaty."
          error={errors.fields.timezone}
        />
      </div>
      <TimezoneOptions />
      <div className="mt-4 space-y-3">
        <FormAlert message={errors.form} requestId={errors.requestId} />
        <button type="submit" className={primaryButton} disabled={create.isPending}>
          {create.isPending ? 'Creating…' : 'Create venue'}
        </button>
      </div>
    </form>
  )
}
