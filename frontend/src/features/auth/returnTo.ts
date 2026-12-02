import type { Location } from 'react-router'

/**
 * Куда вернуться после входа или регистрации (раздел 7, «Навигация и доступ»). Адрес едет в state перехода
 * на /login и /register: { from: '/events?q=jazz' }. Его кладут ссылки Log in и Register в шапке,
 * а позже — защищённые маршруты при переходе гостя на /login.
 */
export interface ReturnState {
  from: string
}

const FALLBACK = '/events'

/** Адрес из state.from, если он внутренний и не ведёт снова на форму входа; иначе /events. */
export function returnPath(state: unknown): string {
  const from = typeof state === 'object' && state !== null && 'from' in state ? state.from : undefined
  // Только путь этого сайта: «//host» и «/\host» браузер понял бы как другой сайт.
  if (typeof from !== 'string' || !/^\/(?![/\\])/.test(from) || isAuthPage(from)) {
    return FALLBACK
  }
  return from
}

/** State для ссылок на /login и /register: текущий адрес, а на самих формах — уже сохранённый, чтобы он не терялся. */
export function returnState(location: Location): ReturnState {
  if (isAuthPage(location.pathname)) {
    return { from: returnPath(location.state) }
  }
  return { from: location.pathname + location.search + location.hash }
}

function isAuthPage(path: string): boolean {
  return /^\/(login|register)(?=[/?#]|$)/.test(path)
}
