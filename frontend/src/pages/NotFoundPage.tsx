import { Link } from 'react-router'

/** Адрес, которого нет среди маршрутов интерфейса. */
export function NotFoundPage() {
  return (
    <section>
      <h1 className="text-2xl font-bold">Page not found</h1>
      <p className="mt-2 text-slate-600">
        <Link to="/events" className="underline">
          Go to events
        </Link>
      </p>
    </section>
  )
}
