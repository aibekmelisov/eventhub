/**
 * Время показа в форме организатора вводится в часовом поясе зала (input type=datetime-local), а сервер ждёт UTC.
 * Перевод через Intl, без библиотек: смещение пояса на нужный момент берётся из Intl.DateTimeFormat.
 */

/** Смещение пояса от UTC в миллисекундах в момент utcMillis (с учётом летнего времени). */
function offsetAt(utcMillis: number, timeZone: string): number {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone,
    hourCycle: 'h23',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).formatToParts(new Date(utcMillis))
  const get = (type: string) => Number(parts.find((part) => part.type === type)?.value)
  const asUtc = Date.UTC(get('year'), get('month') - 1, get('day'), get('hour'), get('minute'), get('second'))
  return asUtc - Math.floor(utcMillis / 1000) * 1000
}

/** «2026-12-11T19:00» в Asia/Bishkek → «2026-12-11T13:00:00Z». null, если строка не дата. */
export function zonedInputToUtc(local: string, timeZone: string): string | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})$/.exec(local)
  if (!match) {
    return null
  }
  const [, year, month, day, hour, minute] = match.map(Number)
  const wallClock = Date.UTC(year, month - 1, day, hour, minute)
  // Первое приближение по смещению в этот момент, затем уточнение: на переходе летнего времени смещение другое.
  let utc = wallClock - offsetAt(wallClock, timeZone)
  utc = wallClock - offsetAt(utc, timeZone)
  return new Date(utc).toISOString().replace('.000Z', 'Z')
}

/** «2026-12-11T13:00:00Z» в Asia/Bishkek → «2026-12-11T19:00» для input type=datetime-local. */
export function utcToZonedInput(iso: string, timeZone: string): string {
  const utc = Date.parse(iso)
  return new Date(utc + offsetAt(utc, timeZone)).toISOString().slice(0, 16)
}
