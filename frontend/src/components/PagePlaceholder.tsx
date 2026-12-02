import type { ReactNode } from 'react'

/** Заглушка экрана, пока он не сделан: заголовок и короткое пояснение. */
export function PagePlaceholder({ title, children }: { title: string; children: ReactNode }) {
  return (
    <section>
      <h1 className="text-2xl font-bold">{title}</h1>
      <p className="mt-2 text-slate-600">{children}</p>
    </section>
  )
}
