import { expect, test } from '@playwright/test'
import {
  bookViaApi,
  cancelViaApi,
  firstUpcomingPerformanceId,
  otherCustomer,
  parseSeatLabel,
  registerInBrowser,
  seatButton,
  seatMap,
  uniqueEmail,
} from './helpers.ts'

// Места ищутся по aria-label (раздел 7, «Карта мест»), а не по классам: так их видит и читалка экрана.
const AVAILABLE = /, available$/

test('a new customer books two seats and sees them in upcoming bookings', async ({ page }) => {
  await registerInBrowser(page, 'E2E Buyer', uniqueEmail('e2e-buyer'))

  // Первый будущий показ: первая карточка каталога, её ближайший показ.
  await page.goto('/events')
  await page.locator('main h2 a').first().click()
  await page.getByRole('link', { name: /^Choose seats for / }).first().click()
  await expect(page).toHaveURL(/\/performances\/[^/]+$/)

  const free = page.getByRole('button', { name: AVAILABLE })
  const labels = [await free.nth(0).getAttribute('aria-label'), await free.nth(1).getAttribute('aria-label')]
  const seats = labels.map((label) => parseSeatLabel(label ?? ''))
  for (const seat of seats) {
    await seatButton(page, seat.row, seat.number).click()
  }
  await expect(page.getByText(/^2 seats selected, total /)).toBeVisible()

  await page.getByRole('button', { name: 'Continue to checkout' }).click()
  await page.getByRole('button', { name: 'Confirm' }).click()
  await expect(page.getByText('Booking confirmed.')).toBeVisible()
  const reference = page.url().split('/').pop() ?? ''

  try {
    // «Мои бронирования» из шапки, вкладка Upcoming: бронь есть; в ней ровно эти места.
    await page.getByRole('navigation', { name: 'Main' }).getByRole('link', { name: 'My bookings' }).click()
    await expect(page.getByRole('link', { name: 'Upcoming' })).toHaveAttribute('aria-current', 'page')
    const card = page.getByRole('listitem').filter({ hasText: `Booking ${reference}` })
    await expect(card).toContainText('2 tickets')
    await card.getByRole('link').click()
    const rows = page.locator('main tbody tr')
    await expect(rows).toHaveCount(2)
    for (const [index, seat] of seats.entries()) {
      await expect(rows.nth(index).locator('td').nth(0)).toHaveText(seat.row)
      await expect(rows.nth(index).locator('td').nth(1)).toHaveText(String(seat.number))
    }
  } finally {
    // Освобождаем места для следующих прогонов (page.request — с той же сессией, что у страницы).
    await cancelViaApi(page.request, reference)
  }
})

test('a seat taken by another customer during checkout is reported and unselected', async ({ page, baseURL }) => {
  await registerInBrowser(page, 'E2E Slow Buyer', uniqueEmail('e2e-slow'))
  const performanceId = await firstUpcomingPerformanceId(page.request)
  await page.goto(`/performances/${performanceId}`)

  const label = (await page.getByRole('button', { name: AVAILABLE }).first().getAttribute('aria-label')) ?? ''
  const { row, number } = parseSeatLabel(label)
  await seatButton(page, row, number).click()
  await expect(seatButton(page, row, number)).toHaveAccessibleName(/, selected$/)
  await page.getByRole('button', { name: 'Continue to checkout' }).click()
  await expect(page.getByRole('button', { name: 'Confirm' })).toBeVisible()

  // Пока покупатель на оформлении, это же место покупает другой — через API, в своём контексте.
  const other = await otherCustomer(baseURL)
  const seatId = (await seatMap(other, performanceId)).find((seat) => seat.row === row && seat.number === number)?.id
  expect(seatId).toBeTruthy()
  const otherReference = await bookViaApi(other, performanceId, [seatId!])

  await page.getByRole('button', { name: 'Confirm' }).click()

  await expect(page.getByText(`Seat ${row}${number} was just taken. Please choose another seat.`)).toBeVisible()
  await expect(page).toHaveURL(new RegExp(`/performances/${performanceId}$`))
  await expect(seatButton(page, row, number)).toHaveAccessibleName(/, booked$/)
  await expect(seatButton(page, row, number)).toHaveAttribute('aria-pressed', 'false')
  await expect(page.getByText('No seats selected')).toBeVisible()

  await cancelViaApi(other, otherReference)
  await other.dispose()
})

test('a booked seat on the map cannot be selected', async ({ page, baseURL }) => {
  const other = await otherCustomer(baseURL)
  const performanceId = await firstUpcomingPerformanceId(other)
  const seat = (await seatMap(other, performanceId)).find((candidate) => candidate.status === 'AVAILABLE')
  expect(seat).toBeTruthy()
  const reference = await bookViaApi(other, performanceId, [seat!.id])

  await page.goto(`/performances/${performanceId}`)
  const booked = seatButton(page, seat!.row, seat!.number)
  await expect(booked).toHaveAccessibleName(/, booked$/)
  await expect(booked).toBeDisabled()
  // Нажатие мимо проверок Playwright: даже так место не выбирается.
  await booked.click({ force: true })
  await expect(booked).toHaveAttribute('aria-pressed', 'false')
  await expect(page.getByText('No seats selected')).toBeVisible()
  await expect(page.getByRole('button', { name: 'Continue to checkout' })).toBeDisabled()

  await cancelViaApi(other, reference)
  await other.dispose()
})
