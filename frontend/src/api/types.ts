/** Ответы API (раздел 5). Поля совпадают с record-классами сервера; время — строка ISO 8601 в UTC. */

export type Role = 'CUSTOMER' | 'ORGANIZER' | 'ADMIN'

/** Профиль: ответ GET /api/me, входа и регистрации. */
export interface CurrentUser {
  id: string
  name: string
  email: string
  role: Role
}

export const EVENT_CATEGORIES = ['CONCERT', 'THEATRE', 'OTHER'] as const

export type EventCategory = (typeof EVENT_CATEGORIES)[number]

export const CATEGORY_LABELS: Record<EventCategory, string> = {
  CONCERT: 'Concert',
  THEATRE: 'Theatre',
  OTHER: 'Other',
}

export function isEventCategory(value: string): value is EventCategory {
  return (EVENT_CATEGORIES as readonly string[]).includes(value)
}

/** Зал; timezone нужен, чтобы показывать время показа в поясе зала, а не браузера. */
export interface VenueSummary {
  id: string
  name: string
  city: string
  address: string
  timezone: string
}

export interface PerformanceSummary {
  id: string
  startsAt: string
  venue: VenueSummary
}

/** Карточка каталога: будущие показы, подходящие под фильтры, ближайший первым. */
export interface EventSummary {
  id: string
  title: string
  category: EventCategory
  imageUrl: string | null
  performances: PerformanceSummary[]
}

/** Страница списка: page с 1, limit — размер страницы. */
export interface PageResponse<T> {
  items: T[]
  total: number
  page: number
  limit: number
}

export interface ItemsResponse<T> {
  items: T[]
}
