import type { SeatView, ZoneWithPrice } from '../../api/types.ts'
import { priceForSpeech } from '../../lib/format.ts'

/** Лимит мест в одной брони (раздел 6, BR-3). */
export const MAX_SEATS = 10

/** Подпись места: «A12». */
export function seatName(seat: Pick<SeatView, 'row' | 'number'>): string {
  return `${seat.row}${seat.number}`
}

export type SeatState = 'available' | 'selected' | 'booked' | 'unpriced'

/** aria-label места (раздел 7): «Row A, seat 12, Stalls, 35 EUR, available». */
export function seatAriaLabel(seat: SeatView, zone: ZoneWithPrice | undefined, state: SeatState): string {
  const zoneName = zone?.name ?? 'Unknown zone'
  if (state === 'unpriced' || zone?.priceCents == null) {
    return `Row ${seat.row}, seat ${seat.number}, ${zoneName}, not on sale`
  }
  return `Row ${seat.row}, seat ${seat.number}, ${zoneName}, ${priceForSpeech(zone.priceCents)}, ${state}`
}

/** Можно ли выбрать место: свободно и у зоны есть цена. */
export function isSelectable(seat: SeatView, zone: ZoneWithPrice | undefined): boolean {
  return seat.status === 'AVAILABLE' && zone?.priceCents != null
}

/** «Seat A12 was just taken…» — сообщение после 409 SEAT_UNAVAILABLE (раздел 7, «Обработка ошибок»). */
export function takenMessage(names: string[]): string {
  if (names.length === 0) {
    return 'Some of your seats were just taken. Please choose other seats.'
  }
  if (names.length === 1) {
    return `Seat ${names[0]} was just taken. Please choose another seat.`
  }
  return `Seats ${names.join(', ')} were just taken. Please choose other seats.`
}

/** Что передаётся между картой мест и оформлением через state роутера. */
export interface CheckoutState {
  seatIds: string[]
}

export interface SeatMapState {
  /** Места, которые остаются выбранными после возврата с оформления. */
  selectedSeatIds?: string[]
  /** Сообщение над картой, например о занятых местах. */
  notice?: string
  /** Сервер ответил 422 PERFORMANCE_STARTED: показ уже начался. */
  started?: boolean
}

function stringArray(value: unknown): string[] | undefined {
  return Array.isArray(value) && value.every((item) => typeof item === 'string') ? value : undefined
}

export function readCheckoutState(state: unknown): CheckoutState | null {
  const seatIds = typeof state === 'object' && state !== null && 'seatIds' in state ? stringArray(state.seatIds) : undefined
  return seatIds && seatIds.length > 0 ? { seatIds } : null
}

export function readSeatMapState(state: unknown): SeatMapState {
  if (typeof state !== 'object' || state === null) {
    return {}
  }
  const record = state as Record<string, unknown>
  return {
    selectedSeatIds: stringArray(record.selectedSeatIds),
    notice: typeof record.notice === 'string' ? record.notice : undefined,
    started: record.started === true,
  }
}
