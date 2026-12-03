import { Link } from 'react-router'
import { linkClass } from './ui.ts'

/** Ресурса нет (404) или он чужой — сервер отвечает одинаково, и экран тоже (раздел 5). */
export function NotFound({ title, backTo, backLabel }: { title: string; backTo: string; backLabel: string }) {
  return (
    <section>
      <title>Not found · EventHub</title>
      <h1 className="text-2xl font-bold">{title}</h1>
      <p className="mt-2 text-slate-600">
        <Link to={backTo} className={linkClass}>
          {backLabel}
        </Link>
      </p>
    </section>
  )
}
