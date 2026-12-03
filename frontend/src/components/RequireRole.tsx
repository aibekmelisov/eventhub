import { Link, Navigate, Outlet, useLocation } from 'react-router'
import { useMe } from '../api/auth.ts'
import type { Role } from '../api/types.ts'
import { ErrorState } from './ErrorState.tsx'
import { Loading } from './Loading.tsx'
import { linkClass } from './ui.ts'

/**
 * Защищённые маршруты (раздел 7, «Навигация и доступ»): сессию проверяет GET /api/me.
 * Гость уходит на /login и вернётся сюда после входа; чужая роль видит Access denied, а не пустой экран.
 * Это только удобство: права всё равно проверяет сервер.
 */
export function RequireRole({ roles }: { roles?: Role[] }) {
  const location = useLocation()
  const me = useMe()

  if (me.isPending) {
    return <Loading />
  }
  if (me.isError) {
    return <ErrorState error={me.error} onRetry={() => void me.refetch()} />
  }
  if (!me.data) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search + location.hash }} />
  }
  if (roles && !roles.includes(me.data.role)) {
    return <AccessDenied />
  }
  return <Outlet />
}

export function AccessDenied() {
  return (
    <section>
      <title>Access denied · EventHub</title>
      <h1 className="text-2xl font-bold">Access denied</h1>
      <p className="mt-2 text-slate-600">Your account does not have access to this page.</p>
      <p className="mt-4">
        <Link to="/events" className={linkClass}>
          Go to events
        </Link>
      </p>
    </section>
  )
}
