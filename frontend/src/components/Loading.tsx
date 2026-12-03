/** Загрузка экрана: текст для читалки экрана и серые полосы вместо содержимого (раздел 7, «Состояния экранов»). */
export function Loading({ label = 'Loading…' }: { label?: string }) {
  return (
    <div role="status" className="space-y-3">
      <span className="sr-only">{label}</span>
      <div aria-hidden="true" className="animate-pulse space-y-3 motion-reduce:animate-none">
        <div className="h-7 w-1/2 rounded bg-slate-200" />
        <div className="h-4 w-3/4 rounded bg-slate-100" />
        <div className="h-4 w-2/3 rounded bg-slate-100" />
        <div className="h-32 w-full rounded bg-slate-100" />
      </div>
    </div>
  )
}
