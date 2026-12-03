/**
 * Дата и время показа в часовом поясе зала, а не браузера (раздел 7, «Форматирование»):
 * 2026-12-11T13:00:00Z в Asia/Bishkek → «Fri, 11 Dec 2026, 19:00».
 */
export function formatDateTime(iso: string, timeZone: string): string {
  return new Intl.DateTimeFormat('en-GB', {
    weekday: 'short',
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    timeZone,
  }).format(new Date(iso))
}

/** Время события в системе (создание, отмена) — в поясе браузера: «3 Dec 2026, 14:05». */
export function formatTimestamp(iso: string): string {
  return new Intl.DateTimeFormat('en-GB', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(iso))
}

const euro = new Intl.NumberFormat('en-IE', { style: 'currency', currency: 'EUR' })

/** Деньги: сервер отдаёт центы, на 100 они делятся только при показе (раздел 7). 3500 → «€35.00». */
export function formatMoney(cents: number): string {
  return euro.format(cents / 100)
}

/** Цена для aria-label места: «35 EUR», «35.50 EUR» (раздел 7, «Карта мест»). */
export function priceForSpeech(cents: number): string {
  return `${cents % 100 === 0 ? cents / 100 : (cents / 100).toFixed(2)} EUR`
}

/** Показ уже начался: бронь и отмена недоступны (раздел 6). */
export function hasStarted(startsAt: string, now: number = Date.now()): boolean {
  return Date.parse(startsAt) <= now
}
