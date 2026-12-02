import { Link, useSearchParams } from 'react-router'
import { useEventSearch } from '../api/catalog.ts'
import { ErrorState } from '../components/ErrorState.tsx'
import { EventCard, EventCardSkeleton } from '../features/catalog/EventCard.tsx'
import { SearchForm } from '../features/catalog/SearchForm.tsx'
import {
  filtersToSearch,
  hasFilters,
  readFilters,
  readPage,
  toSearchParams,
  type CatalogFilters,
} from '../features/catalog/filters.ts'

/** /events — каталог (раздел 7): поиск и фильтры в адресе, карточки событий, страницы. */
export function EventsPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const filters = readFilters(searchParams)
  const page = readPage(searchParams)
  const events = useEventSearch(toSearchParams(filters, page))

  // Новый поиск — новая запись в истории и снова первая страница.
  const search = (next: CatalogFilters) => setSearchParams(filtersToSearch(next))
  const clear = () => setSearchParams({})
  const pageHref = (target: number) => {
    const query = filtersToSearch(filters, target).toString()
    return query ? `/events?${query}` : '/events'
  }

  const data = events.data
  const loadingNew = events.isPending || (events.isFetching && events.isPlaceholderData)
  let status = ''
  if (loadingNew) {
    status = 'Loading events…'
  } else if (data && data.items.length === 0) {
    status = 'No events match your search'
  } else if (data) {
    status = `${data.total} ${data.total === 1 ? 'event' : 'events'} found`
  }

  return (
    <section>
      <title>Events · EventHub</title>
      <h1 className="text-2xl font-bold">Events</h1>
      <div className="mt-6">
        <SearchForm key={filtersToSearch(filters).toString()} initial={filters} onSearch={search} onClear={clear} />
      </div>

      {/* Итог поиска объявляется читалке экрана; пустой результат уже сказан в блоке ниже, поэтому тогда — только для неё. */}
      <p
        role="status"
        className={data && data.items.length > 0 && !loadingNew ? 'mt-6 text-sm text-slate-600' : 'sr-only'}
      >
        {status}
      </p>

      <div className="mt-4">
        {events.isPending ? (
          <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            <EventCardSkeleton />
            <EventCardSkeleton />
            <EventCardSkeleton />
          </ul>
        ) : events.isError ? (
          <ErrorState error={events.error} onRetry={() => void events.refetch()} />
        ) : events.data.items.length === 0 ? (
          <EmptyState filtered={hasFilters(filters) || page > 1} onClear={clear} />
        ) : (
          <div aria-busy={loadingNew} className={loadingNew ? 'opacity-60 transition-opacity' : undefined}>
            <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {events.data.items.map((event) => (
                <EventCard key={event.id} event={event} />
              ))}
            </ul>
            <Pagination
              page={events.data.page}
              totalPages={Math.ceil(events.data.total / events.data.limit)}
              hrefFor={pageHref}
            />
          </div>
        )}
      </div>
    </section>
  )
}

/** Пусто (FR-2): сообщение и Clear filters. Без фильтров — просто нет будущих событий. */
function EmptyState({ filtered, onClear }: { filtered: boolean; onClear: () => void }) {
  return (
    <div className="rounded-lg border border-dashed border-slate-300 bg-white p-8 text-center">
      <p className="font-medium">{filtered ? 'No events match your search' : 'No upcoming events yet'}</p>
      {filtered && (
        <button
          type="button"
          onClick={onClear}
          className="mt-4 rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
        >
          Clear filters
        </button>
      )}
    </div>
  )
}

function Pagination({ page, totalPages, hrefFor }: { page: number; totalPages: number; hrefFor: (page: number) => string }) {
  if (totalPages <= 1) {
    return null
  }
  const linkClass = 'rounded-md border border-slate-300 bg-white px-3 py-1.5 text-sm hover:border-slate-500'
  return (
    <nav aria-label="Pagination" className="mt-6 flex items-center justify-between gap-4">
      {page > 1 ? (
        <Link to={hrefFor(page - 1)} className={linkClass}>
          Previous
        </Link>
      ) : (
        <span />
      )}
      <span className="text-sm text-slate-600">
        Page {page} of {totalPages}
      </span>
      {page < totalPages ? (
        <Link to={hrefFor(page + 1)} className={linkClass}>
          Next
        </Link>
      ) : (
        <span />
      )}
    </nav>
  )
}
