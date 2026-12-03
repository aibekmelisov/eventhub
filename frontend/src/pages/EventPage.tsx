import { Link, useParams } from 'react-router'
import { useEvent } from '../api/performances.ts'
import { CATEGORY_LABELS } from '../api/types.ts'
import { QueryState } from '../components/QueryState.tsx'
import { card, primaryButton } from '../components/ui.ts'
import { formatDateTime } from '../lib/format.ts'

/** /events/:id — описание, картинка и будущие показы (раздел 7). */
export function EventPage() {
  const { id = '' } = useParams()
  const event = useEvent(id)

  return (
    <QueryState query={event} notFound={{ title: 'Event not found', backTo: '/events', backLabel: 'Back to events' }}>
      {(data) => (
        <article>
          <title>{`${data.title} · EventHub`}</title>
          <p className="text-xs font-semibold tracking-wide text-slate-500 uppercase">
            {CATEGORY_LABELS[data.category] ?? data.category}
          </p>
          <h1 className="mt-1 text-3xl font-bold">{data.title}</h1>
          <div className="mt-6 grid gap-6 md:grid-cols-[1fr_20rem]">
            <div>
              {/* Сервер принимает только https-картинки (раздел 8). alt пустой: картинка украшает, смысл в тексте. */}
              {data.imageUrl && (
                <img src={data.imageUrl} alt="" className="mb-4 max-h-80 w-full rounded-lg object-cover" />
              )}
              {/* Описание — обычный текст, не HTML: защита от XSS (раздел 7). */}
              <p className="whitespace-pre-line text-slate-700">{data.description || 'No description yet.'}</p>
            </div>
            <section aria-labelledby="performances-heading" className={card}>
              <h2 id="performances-heading" className="font-semibold">
                Performances
              </h2>
              {data.performances.length === 0 ? (
                <p className="mt-2 text-sm text-slate-600">No upcoming performances.</p>
              ) : (
                <ul className="mt-3 space-y-3">
                  {data.performances.map((performance) => (
                    <li key={performance.id} className="border-t border-slate-100 pt-3 first:border-t-0 first:pt-0">
                      <p className="font-medium">
                        <time dateTime={performance.startsAt}>
                          {formatDateTime(performance.startsAt, performance.venue.timezone)}
                        </time>
                      </p>
                      <p className="text-sm text-slate-600">
                        {performance.venue.name}, {performance.venue.city}
                      </p>
                      <Link
                        to={`/performances/${performance.id}`}
                        className={`mt-2 inline-block ${primaryButton}`}
                        aria-label={`Choose seats for ${formatDateTime(performance.startsAt, performance.venue.timezone)}`}
                      >
                        Choose seats
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </div>
        </article>
      )}
    </QueryState>
  )
}
