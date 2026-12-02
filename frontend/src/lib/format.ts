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
