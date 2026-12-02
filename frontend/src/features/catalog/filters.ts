import type { EventSearchParams } from '../../api/catalog.ts'
import { isEventCategory, type EventCategory } from '../../api/types.ts'

/**
 * Фильтры каталога живут в адресе страницы, поэтому поиск можно отправить ссылкой, обновить и вернуть кнопкой «Назад»:
 * /events?q=symphony&city=Bishkek&category=CONCERT&from=2026-12-11&to=2026-12-12&page=2
 * Даты в адресе — как в input type=date (YYYY-MM-DD); в ISO UTC они переводятся только для запроса к API.
 */
export interface CatalogFilters {
  q: string
  city: string
  category: EventCategory | ''
  from: string
  to: string
}

/** Читает фильтры из адреса. Неверные значения (category=FOO, from=вчера) пропускаются, а не уходят на сервер за 400. */
export function readFilters(params: URLSearchParams): CatalogFilters {
  const category = params.get('category') ?? ''
  const from = params.get('from') ?? ''
  const to = params.get('to') ?? ''
  return {
    q: params.get('q') ?? '',
    city: params.get('city') ?? '',
    category: isEventCategory(category) ? category : '',
    from: isDateInputValue(from) ? from : '',
    to: isDateInputValue(to) ? to : '',
  }
}

export function readPage(params: URLSearchParams): number {
  const page = Number(params.get('page'))
  return Number.isInteger(page) && page > 1 ? page : 1
}

/** Адрес для фильтров и страницы: только заданные фильтры, page — если не первая. */
export function filtersToSearch(filters: CatalogFilters, page = 1): URLSearchParams {
  const params = new URLSearchParams()
  for (const key of ['q', 'city', 'category', 'from', 'to'] as const) {
    const value = filters[key].trim()
    if (value) {
      params.set(key, value)
    }
  }
  if (page > 1) {
    params.set('page', String(page))
  }
  return params
}

export function hasFilters(filters: CatalogFilters): boolean {
  return filtersToSearch(filters).toString() !== ''
}

/** Параметры для GET /api/events: from — 00:00:00, to — 23:59:59 выбранного дня в UTC (на сервере to включительно). */
export function toSearchParams(filters: CatalogFilters, page: number): EventSearchParams {
  return {
    q: filters.q.trim() || undefined,
    city: filters.city || undefined,
    category: filters.category || undefined,
    from: filters.from ? dayStartUtc(filters.from) : undefined,
    to: filters.to ? dayEndUtc(filters.to) : undefined,
    page: page > 1 ? page : undefined,
  }
}

/** 2026-12-11 → 2026-12-11T00:00:00Z */
export function dayStartUtc(date: string): string {
  return `${date}T00:00:00Z`
}

/** 2026-12-11 → 2026-12-11T23:59:59Z */
export function dayEndUtc(date: string): string {
  return `${date}T23:59:59Z`
}

/** Значение input type=date: YYYY-MM-DD и настоящая дата (2026-02-30 не подходит). */
export function isDateInputValue(value: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) {
    return false
  }
  const time = Date.parse(dayStartUtc(value))
  return !Number.isNaN(time) && new Date(time).toISOString().startsWith(value)
}
