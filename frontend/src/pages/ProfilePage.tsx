import { useMe } from '../api/auth.ts'
import { ROLE_LABELS } from '../api/types.ts'
import { card } from '../components/ui.ts'

/** /profile — имя, email, роль. Маршрут защищён: сюда попадает только вошедший. */
export function ProfilePage() {
  const me = useMe()
  if (!me.data) {
    return null
  }
  return (
    <section className="mx-auto max-w-md">
      <title>Profile · EventHub</title>
      <h1 className="text-2xl font-bold">Profile</h1>
      <dl className={`mt-6 grid grid-cols-[6rem_1fr] gap-y-3 ${card}`}>
        <dt className="text-slate-600">Name</dt>
        <dd className="break-words">{me.data.name}</dd>
        <dt className="text-slate-600">Email</dt>
        <dd className="break-all">{me.data.email}</dd>
        <dt className="text-slate-600">Role</dt>
        <dd>{ROLE_LABELS[me.data.role]}</dd>
      </dl>
    </section>
  )
}
