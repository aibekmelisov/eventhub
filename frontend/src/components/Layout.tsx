import { NavLink, Outlet, ScrollRestoration, useLocation } from 'react-router'
import { useLogout, useMe } from '../api/auth.ts'
import { returnState } from '../features/auth/returnTo.ts'

const linkClass = ({ isActive }: { isActive: boolean }) =>
  isActive ? 'font-semibold text-slate-900' : 'text-slate-600 hover:text-slate-900'

/** Общая рамка всех экранов: шапка с навигацией и место для текущей страницы. */
export function Layout() {
  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <nav className="mx-auto flex max-w-5xl flex-wrap items-center gap-x-4 gap-y-2 px-4 py-3 sm:gap-x-6" aria-label="Main">
          <NavLink to="/events" className="text-lg font-bold">
            EventHub
          </NavLink>
          <NavLink to="/events" end className={linkClass}>
            Events
          </NavLink>
          <RoleLinks />
          <div className="ml-auto flex min-w-0 items-center gap-4">
            <AccountLinks />
          </div>
        </nav>
      </header>
      <main className="mx-auto max-w-5xl px-4 py-8">
        <Outlet />
      </main>
      {/* Новый адрес открывается сверху, «Назад» возвращает прежнюю прокрутку. */}
      <ScrollRestoration />
    </div>
  )
}

/** Ссылки кабинетов по роли. Только удобство: права проверяет сервер (раздел 7). */
function RoleLinks() {
  const me = useMe()
  switch (me.data?.role) {
    case 'CUSTOMER':
      return (
        <NavLink to="/bookings" className={linkClass}>
          My bookings
        </NavLink>
      )
    case 'ORGANIZER':
      return (
        <NavLink to="/organizer" className={linkClass}>
          My events
        </NavLink>
      )
    case 'ADMIN':
      return (
        <>
          <NavLink to="/admin/venues" className={linkClass}>
            Venues
          </NavLink>
          <NavLink to="/admin/events" className={linkClass}>
            All events
          </NavLink>
          <NavLink to="/admin/users" className={linkClass}>
            Users
          </NavLink>
        </>
      )
    default:
      return null
  }
}

/** Гость: Log in и Register. Вошедший: имя и Log out. Пока GET /api/me не ответил — ничего, чтобы шапка не мигала. */
function AccountLinks() {
  const location = useLocation()
  const me = useMe()
  const logoutMutation = useLogout()

  if (me.data) {
    return (
      <>
        <NavLink to="/profile" className={(state) => `truncate ${linkClass(state)}`} title={me.data.email}>
          {me.data.name}
        </NavLink>
        <button
          type="button"
          onClick={() => logoutMutation.mutate()}
          disabled={logoutMutation.isPending}
          className="shrink-0 text-slate-600 hover:text-slate-900 disabled:opacity-60"
        >
          Log out
        </button>
        {logoutMutation.isError && (
          <span role="alert" className="shrink-0 text-sm text-red-700">
            Could not log out
          </span>
        )}
      </>
    )
  }
  if (me.isPending) {
    return null
  }
  // Гость, а также если /api/me не ответил вовсе: войти можно попробовать всё равно.
  const state = returnState(location)
  return (
    <>
      <NavLink to="/login" state={state} className={linkClass}>
        Log in
      </NavLink>
      <NavLink to="/register" state={state} className={linkClass}>
        Register
      </NavLink>
    </>
  )
}
