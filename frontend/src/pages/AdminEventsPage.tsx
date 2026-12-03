import { useSearchParams } from 'react-router'
import { useAdminEvents, useSetEventHidden } from '../api/admin.ts'
import { formErrors } from '../api/formErrors.ts'
import { CATEGORY_LABELS } from '../api/types.ts'
import { ErrorState } from '../components/ErrorState.tsx'
import { FormAlert } from '../components/FormAlert.tsx'
import { Loading } from '../components/Loading.tsx'
import { Pagination } from '../components/Pagination.tsx'
import { pageFrom, pageHref } from '../lib/pages.ts'
import { secondaryButton, table, td, th } from '../components/ui.ts'
import { eventStatus } from '../lib/eventStatus.ts'

/** /admin/events — все события, включая черновики и скрытые, с переключателем видимости (раздел 7). */
export function AdminEventsPage() {
  const [params] = useSearchParams()
  const page = pageFrom(params)
  const events = useAdminEvents(page)
  const setHidden = useSetEventHidden()
  const error = setHidden.error ? formErrors(setHidden.error, []) : undefined

  return (
    <section>
      <title>Events · Admin · EventHub</title>
      <h1 className="text-2xl font-bold">All events</h1>
      <div className="mt-6 space-y-4">
        <FormAlert message={error?.form} requestId={error?.requestId} />
        {events.isPending ? (
          <Loading label="Loading events…" />
        ) : events.isError ? (
          <ErrorState error={events.error} onRetry={() => void events.refetch()} />
        ) : (
          <>
            <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
              <table className={table}>
                <thead>
                  <tr>
                    <th className={th}>Title</th>
                    <th className={th}>Category</th>
                    <th className={th}>Organizer</th>
                    <th className={th}>Status</th>
                    <th className={th}>Visibility</th>
                  </tr>
                </thead>
                <tbody>
                  {events.data.items.map((event) => (
                    <tr key={event.id}>
                      <td className={td}>{event.title}</td>
                      <td className={td}>{CATEGORY_LABELS[event.category]}</td>
                      <td className={td}>{event.organizer.name}</td>
                      <td className={td}>{eventStatus(event)}</td>
                      <td className={td}>
                        <button
                          type="button"
                          className={secondaryButton}
                          disabled={setHidden.isPending}
                          aria-label={`${event.hiddenByAdmin ? 'Show' : 'Hide'} ${event.title}`}
                          onClick={() => setHidden.mutate({ id: event.id, hiddenByAdmin: !event.hiddenByAdmin })}
                        >
                          {event.hiddenByAdmin ? 'Show' : 'Hide'}
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination
              page={page}
              totalPages={Math.ceil(events.data.total / events.data.limit)}
              hrefFor={(target) => pageHref('/admin/events', params, target)}
            />
          </>
        )}
      </div>
    </section>
  )
}
