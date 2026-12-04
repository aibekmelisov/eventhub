import { expect, request, type APIRequestContext, type Page } from '@playwright/test'

export const PASSWORD = 'E2e-password-123'

/** Свой email на каждого пользователя: лимит попыток входа считается по IP и email (раздел 8). */
export function uniqueEmail(prefix: string): string {
  return `${prefix}-${Date.now()}-${Math.random().toString(36).slice(2, 8)}@example.com`
}

export interface SeatView {
  id: string
  row: string
  number: number
  zoneId: string
  status: 'AVAILABLE' | 'BOOKED'
}

/** Ближайший будущий показ: каталог отсортирован по ближайшему показу (раздел 6). */
export async function firstUpcomingPerformanceId(api: APIRequestContext): Promise<string> {
  const response = await api.get('/api/events')
  expect(response.ok()).toBeTruthy()
  const { items } = (await response.json()) as { items: { performances: { id: string }[] }[] }
  expect(items.length, 'в каталоге есть события').toBeGreaterThan(0)
  return items[0].performances[0].id
}

export async function seatMap(api: APIRequestContext, performanceId: string): Promise<SeatView[]> {
  const response = await api.get(`/api/performances/${performanceId}/seats`)
  expect(response.ok()).toBeTruthy()
  return ((await response.json()) as { items: SeatView[] }).items
}

/**
 * Другой покупатель со своей сессией. Отдельный request.newContext(): у page.request общие cookie со страницей,
 * и вход второго покупателя затёр бы сессию первого.
 */
export async function otherCustomer(baseURL: string | undefined): Promise<APIRequestContext> {
  const api = await request.newContext({ baseURL })
  const response = await api.post('/api/auth/register', {
    data: { name: 'Other Customer', email: uniqueEmail('e2e-other'), password: PASSWORD },
  })
  expect(response.status(), 'второй покупатель зарегистрирован').toBe(201)
  return api
}

/** Купить места через API; возвращает референс брони. */
export async function bookViaApi(api: APIRequestContext, performanceId: string, seatIds: string[]): Promise<string> {
  const response = await api.post('/api/bookings', { data: { performanceId, seatIds } })
  expect(response.status(), await response.text()).toBe(201)
  return ((await response.json()) as { reference: string }).reference
}

/** Отменить бронь после теста, чтобы места показа не кончались от прогона к прогону. */
export async function cancelViaApi(api: APIRequestContext, reference: string): Promise<void> {
  const response = await api.post(`/api/bookings/${reference}/cancel`)
  expect(response.ok()).toBeTruthy()
}

/** Регистрация на странице: сессия попадает в cookie браузерного контекста страницы. */
export async function registerInBrowser(page: Page, name: string, email: string): Promise<void> {
  await page.goto('/register')
  await page.getByLabel('Name').fill(name)
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Password').fill(PASSWORD)
  await page.getByRole('button', { name: 'Create account' }).click()
  await expect(page.getByRole('button', { name: 'Log out' })).toBeVisible()
}

/** Кнопка места по началу aria-label: «Row A, seat 12,» — дальше зона, цена и состояние. */
export function seatButton(page: Page, row: string, number: number) {
  return page.getByRole('button', { name: new RegExp(`^Row ${row}, seat ${number}, `) })
}

/** «Row A, seat 12, Stalls, 35 EUR, available» → { row: 'A', number: 12 }. */
export function parseSeatLabel(label: string): { row: string; number: number } {
  const match = /^Row (.+?), seat (\d+), /.exec(label)
  if (!match) throw new Error(`Unexpected seat label: ${label}`)
  return { row: match[1], number: Number(match[2]) }
}
