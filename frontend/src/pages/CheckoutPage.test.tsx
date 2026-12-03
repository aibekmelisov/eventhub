import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter } from 'react-router'
import { RouterProvider } from 'react-router/dom'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { createQueryClient } from '../api/queryClient.ts'
import { routes } from '../router.tsx'
import { performance, seats } from '../test/fixtures.ts'

const customer = { id: 'u1', name: 'Demo Customer', email: 'customer@example.com', role: 'CUSTOMER' }

function json(status: number, body: unknown) {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })
}

/** Сервер для теста: A3 занимают «другие», пока покупатель на оформлении. */
function mockServer() {
  let a3Taken = false
  const requests: { method: string; url: string; body?: unknown }[] = []
  vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
    const url = String(input)
    const method = init?.method ?? 'GET'
    requests.push({ method, url, body: init?.body ? JSON.parse(String(init.body)) : undefined })
    if (url === '/api/me') return json(200, customer)
    if (url === '/api/performances/p1') return json(200, performance)
    if (url === '/api/performances/p1/seats') return json(200, { items: seats(a3Taken ? ['a3'] : []) })
    if (url === '/api/bookings' && method === 'POST') {
      a3Taken = true
      return json(409, {
        code: 'SEAT_UNAVAILABLE',
        message: 'Some seats are already taken',
        details: { unavailableSeatIds: ['a3'] },
        requestId: 'req-1',
      })
    }
    return json(404, { code: 'NOT_FOUND', message: 'Not found' })
  })
  return requests
}

function renderAt(entry: { pathname: string; state?: unknown }) {
  const router = createMemoryRouter(routes, { initialEntries: [entry] })
  render(
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  return router
}

describe('Checkout', () => {
  beforeEach(() => {
    vi.useRealTimers()
  })

  it('on 409 goes back to the map and unselects only the taken seats', async () => {
    const requests = mockServer()
    const router = renderAt({ pathname: '/performances/p1/checkout', state: { seatIds: ['a1', 'a3'] } })
    const user = userEvent.setup()

    await user.click(await screen.findByRole('button', { name: 'Confirm' }))

    // Назад на карту с сообщением о занятом месте.
    expect(await screen.findByText('Seat A3 was just taken. Please choose another seat.')).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/performances/p1')
    expect(requests.find((request) => request.method === 'POST')?.body).toEqual({
      performanceId: 'p1',
      seatIds: ['a1', 'a3'],
    })

    // A1 остался выбранным, A3 снят и теперь занят на перезапрошенной карте.
    expect(await screen.findByRole('button', { name: 'Row A, seat 3, Stalls, 35 EUR, booked' })).toBeDisabled()
    expect(screen.getByRole('button', { name: 'Row A, seat 1, Stalls, 35 EUR, selected' })).toBeInTheDocument()
    const panel = screen.getByRole('complementary', { name: 'Selected seats' })
    expect(within(panel).getByText('1 seat selected, total €35.00')).toBeInTheDocument()
  })

  it('without seats in router state goes back to the seat map', async () => {
    mockServer()
    const router = renderAt({ pathname: '/performances/p1/checkout' })
    expect(await screen.findByRole('button', { name: 'Row A, seat 1, Stalls, 35 EUR, available' })).toBeInTheDocument()
    expect(router.state.location.pathname).toBe('/performances/p1')
  })
})
