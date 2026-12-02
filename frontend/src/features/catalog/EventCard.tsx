import { Link } from 'react-router'
import { CATEGORY_LABELS, type EventSummary } from '../../api/types.ts'
import { formatDateTime } from '../../lib/format.ts'

const MAX_DATES = 3

/** Карточка события (раздел 7): название, категория, даты показов с залом и городом. Ведёт на /events/:id. */
export function EventCard({ event }: { event: EventSummary }) {
  const shown = event.performances.slice(0, MAX_DATES)
  const more = event.performances.length - shown.length

  return (
    // Ссылка — только заголовок, а after:inset-0 растягивает её на всю карточку: кликается вся карточка,
    // а читалка экрана слышит короткую ссылку с названием, а не весь текст карточки.
    <li className="relative rounded-lg border border-slate-200 bg-white p-4 shadow-sm focus-within:ring-2 focus-within:ring-slate-900 hover:border-slate-400">
      <p className="text-xs font-semibold tracking-wide text-slate-500 uppercase">
        {CATEGORY_LABELS[event.category] ?? event.category}
      </p>
      <h2 className="mt-1 text-lg font-semibold">
        <Link to={`/events/${event.id}`} className="after:absolute after:inset-0 focus:outline-none">
          {event.title}
        </Link>
      </h2>
      <ul className="mt-3 space-y-1 text-sm text-slate-700">
        {shown.map((performance) => (
          <li key={performance.id}>
            <time dateTime={performance.startsAt}>
              {formatDateTime(performance.startsAt, performance.venue.timezone)}
            </time>
            <span className="text-slate-500">
              {' · '}
              {performance.venue.name}, {performance.venue.city}
            </span>
          </li>
        ))}
      </ul>
      {more > 0 && (
        <p className="mt-1 text-sm text-slate-500">
          +{more} more {more === 1 ? 'date' : 'dates'}
        </p>
      )}
    </li>
  )
}

/** Заглушка карточки, пока идёт первая загрузка (раздел 7, «Состояния экранов»). */
export function EventCardSkeleton() {
  return (
    <li aria-hidden="true" className="rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
      <div className="animate-pulse space-y-3 motion-reduce:animate-none">
        <div className="h-3 w-16 rounded bg-slate-200" />
        <div className="h-5 w-3/4 rounded bg-slate-200" />
        <div className="h-4 w-full rounded bg-slate-100" />
        <div className="h-4 w-5/6 rounded bg-slate-100" />
      </div>
    </li>
  )
}
