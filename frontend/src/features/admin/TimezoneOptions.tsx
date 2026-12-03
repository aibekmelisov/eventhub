/** Подсказки для поля часового пояса: список IANA из браузера. Проверяет пояс всё равно сервер (400 на неверный). */
export const TIMEZONES_LIST_ID = 'iana-timezones'

const ZONES: string[] = typeof Intl.supportedValuesOf === 'function' ? Intl.supportedValuesOf('timeZone') : []

export function TimezoneOptions() {
  return (
    <datalist id={TIMEZONES_LIST_ID}>
      {ZONES.map((zone) => (
        <option key={zone} value={zone} />
      ))}
    </datalist>
  )
}
