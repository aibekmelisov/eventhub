import { useRef, type SubmitEvent } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router'
import { formErrors, NO_FORM_ERRORS } from '../api/formErrors.ts'
import { useCreateEvent, useOrganizerEvents } from '../api/organizer.ts'
import { CATEGORY_LABELS, EVENT_CATEGORIES, isEventCategory } from '../api/types.ts'
import { ErrorState } from '../components/ErrorState.tsx'
import { FormAlert } from '../components/FormAlert.tsx'
import { Loading } from '../components/Loading.tsx'
import { Pagination } from '../components/Pagination.tsx'
import { pageFrom, pageHref } from '../lib/pages.ts'
import { SelectField, TextField } from '../components/fields.tsx'
import { card, primaryButton, table, td, th } from '../components/ui.ts'
import { useFocusFirstInvalid } from '../components/useFocusFirstInvalid.ts'
import { eventStatus } from '../lib/eventStatus.ts'
import { formText } from '../lib/forms.ts'

const FIELDS = ['title', 'category'] as const

/** /organizer — свои события и создание нового (раздел 7). Новое событие — черновик. */
export function OrganizerPage() {
  const [params] = useSearchParams()
  const page = pageFrom(params)
  const events = useOrganizerEvents(page)

  return (
    <section>
      <title>Organizer · EventHub</title>
      <h1 className="text-2xl font-bold">My events</h1>
      <CreateEventForm />
      <div className="mt-8">
        {events.isPending ? (
          <Loading label="Loading events…" />
        ) : events.isError ? (
          <ErrorState error={events.error} onRetry={() => void events.refetch()} />
        ) : events.data.items.length === 0 ? (
          <p className="text-slate-600">You have no events yet. Create the first one above.</p>
        ) : (
          <>
            <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
              <table className={table}>
                <thead>
                  <tr>
                    <th className={th}>Title</th>
                    <th className={th}>Category</th>
                    <th className={th}>Status</th>
                    <th className={th}>Performances</th>
                  </tr>
                </thead>
                <tbody>
                  {events.data.items.map((event) => (
                    <tr key={event.id}>
                      <td className={td}>
                        <Link to={`/organizer/events/${event.id}`} className="font-medium underline">
                          {event.title}
                        </Link>
                      </td>
                      <td className={td}>{CATEGORY_LABELS[event.category]}</td>
                      <td className={td}>{eventStatus(event)}</td>
                      <td className={td}>{event.performances.length}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination
              page={page}
              totalPages={Math.ceil(events.data.total / events.data.limit)}
              hrefFor={(target) => pageHref('/organizer', params, target)}
            />
          </>
        )}
      </div>
    </section>
  )
}

function CreateEventForm() {
  const navigate = useNavigate()
  const create = useCreateEvent()
  const formRef = useRef<HTMLFormElement>(null)
  useFocusFirstInvalid(formRef, create.error, FIELDS)
  const errors = create.error ? formErrors(create.error, FIELDS) : NO_FORM_ERRORS

  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    const category = formText(data, 'category')
    create.mutate(
      { title: formText(data, 'title'), category: isEventCategory(category) ? category : 'OTHER' },
      { onSuccess: (created) => navigate(`/organizer/events/${created.id}`) },
    )
  }

  return (
    <form ref={formRef} onSubmit={handleSubmit} noValidate className={`mt-6 ${card}`}>
      <h2 className="font-semibold">New event</h2>
      <div className="mt-4 grid gap-4 sm:grid-cols-[1fr_12rem_auto] sm:items-start">
        <TextField label="Title" name="title" error={errors.fields.title} />
        <SelectField label="Category" name="category" defaultValue="CONCERT" error={errors.fields.category}>
          {EVENT_CATEGORIES.map((category) => (
            <option key={category} value={category}>
              {CATEGORY_LABELS[category]}
            </option>
          ))}
        </SelectField>
        <button type="submit" className={`${primaryButton} sm:mt-6`} disabled={create.isPending}>
          {create.isPending ? 'Creating…' : 'Create draft'}
        </button>
      </div>
      <div className="mt-3">
        <FormAlert message={errors.form} requestId={errors.requestId} />
      </div>
    </form>
  )
}
