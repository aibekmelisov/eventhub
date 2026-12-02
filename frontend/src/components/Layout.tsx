import { NavLink, Outlet } from 'react-router'

const linkClass = ({ isActive }: { isActive: boolean }) =>
  isActive ? 'font-semibold text-slate-900' : 'text-slate-600 hover:text-slate-900'

/** Общая рамка всех экранов: шапка с навигацией и место для текущей страницы. */
export function Layout() {
  return (
    <div className="min-h-screen bg-slate-50 text-slate-900">
      <header className="border-b border-slate-200 bg-white">
        <nav className="mx-auto flex max-w-5xl items-center gap-6 px-4 py-3" aria-label="Main">
          <NavLink to="/events" className="text-lg font-bold">
            EventHub
          </NavLink>
          <NavLink to="/events" className={linkClass}>
            Events
          </NavLink>
          <div className="ml-auto flex gap-4">
            <NavLink to="/login" className={linkClass}>
              Log in
            </NavLink>
            <NavLink to="/register" className={linkClass}>
              Register
            </NavLink>
          </div>
        </nav>
      </header>
      <main className="mx-auto max-w-5xl px-4 py-8">
        <Outlet />
      </main>
    </div>
  )
}
