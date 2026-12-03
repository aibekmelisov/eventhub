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

/** Ссылка на событие в ответах показа и брони. */
export interface EventRef {
  id: string
  title: string
  category: EventCategory
}

/** GET /api/events/{id}: событие и его будущие показы. */
export interface EventDetails {
  id: string
  title: string
  category: EventCategory
  description: string | null
  imageUrl: string | null
  performances: PerformanceSummary[]
}

/** Зона зала и цена на этот показ в центах; null — цена не задана, места зоны не продаются. */
export interface ZoneWithPrice {
  id: string
  name: string
  sortOrder: number
  priceCents: number | null
}

/** GET /api/performances/{id}. */
export interface PerformanceDetails {
  id: string
  startsAt: string
  event: EventRef
  venue: VenueSummary
  zones: ZoneWithPrice[]
}

export type SeatStatus = 'AVAILABLE' | 'BOOKED'

/** Место на карте показа: GET /api/performances/{id}/seats. */
export interface SeatView {
  id: string
  row: string
  number: number
  zoneId: string
  status: SeatStatus
}

export type BookingStatus = 'CONFIRMED' | 'CANCELLED'

export interface TicketView {
  id: string
  seatId: string
  row: string
  number: number
  zone: string
  priceCents: number
}

/** Бронь целиком: ответ на создание, просмотр и отмену. */
export interface BookingResponse {
  reference: string
  status: BookingStatus
  event: EventRef
  performanceId: string
  startsAt: string
  venue: VenueSummary
  totalCents: number
  currency: string
  tickets: TicketView[]
  createdAt: string
  cancelledAt: string | null
}

/** Бронь в списке «Мои бронирования». */
export interface BookingSummary {
  reference: string
  status: BookingStatus
  event: EventRef
  performanceId: string
  startsAt: string
  venue: VenueSummary
  ticketCount: number
  totalCents: number
  currency: string
}

export const BOOKING_SCOPES = ['upcoming', 'past', 'cancelled'] as const

export type BookingScope = (typeof BOOKING_SCOPES)[number]

/** Цена зоны в кабинете организатора; null — не задана. */
export interface ZonePriceView {
  zoneId: string
  name: string
  sortOrder: number
  priceCents: number | null
}

export interface OrganizerPerformanceView {
  id: string
  startsAt: string
  venue: VenueSummary
  zones: ZonePriceView[]
  ticketsSold: number
  /** Есть хоть один билет, даже отменённый: тогда показ нельзя перенести, сменить зал или удалить. */
  hasTickets: boolean
}

export interface OrganizerEventView {
  id: string
  title: string
  category: EventCategory
  description: string | null
  imageUrl: string | null
  published: boolean
  hiddenByAdmin: boolean
  createdAt: string
  performances: OrganizerPerformanceView[]
}

export interface SoldSeat {
  row: string
  number: number
  zone: string
  priceCents: number
}

export interface Sale {
  reference: string
  status: BookingStatus
  customerName: string
  totalCents: number
  createdAt: string
  cancelledAt: string | null
  seats: SoldSeat[]
}

/** GET /api/organizer/performances/{id}/bookings. */
export interface PerformanceSales {
  performanceId: string
  startsAt: string
  ticketsSold: number
  revenueCents: number
  bookings: Sale[]
}

export interface AdminSeatView {
  id: string
  row: string
  number: number
  hasTickets: boolean
}

export interface AdminZoneView {
  id: string
  name: string
  sortOrder: number
  seats: AdminSeatView[]
}

export interface AdminVenueView {
  id: string
  name: string
  city: string
  address: string
  timezone: string
  hasTickets: boolean
  zones: AdminZoneView[]
}

export interface AdminEventView {
  id: string
  title: string
  category: EventCategory
  organizer: { id: string; name: string; email: string }
  published: boolean
  hiddenByAdmin: boolean
  createdAt: string
}

export interface AdminUserView {
  id: string
  name: string
  email: string
  role: Role
  createdAt: string
}

export const ROLES: readonly Role[] = ['CUSTOMER', 'ORGANIZER', 'ADMIN']

export const ROLE_LABELS: Record<Role, string> = {
  CUSTOMER: 'Customer',
  ORGANIZER: 'Organizer',
  ADMIN: 'Administrator',
}
