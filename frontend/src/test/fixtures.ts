import type { PerformanceDetails, SeatView } from '../api/types.ts'

/** Показ для тестов: партер 35 € (ряды A и B), балкон 20 € (ряд J). Место A2 занято. */
export const performance: PerformanceDetails = {
  id: 'p1',
  startsAt: '2099-12-11T13:00:00Z',
  event: { id: 'e1', title: 'Winter Symphony Night', category: 'CONCERT' },
  venue: { id: 'v1', name: 'Ala-Too Concert Hall', city: 'Bishkek', address: '1 Test Street', timezone: 'Asia/Bishkek' },
  zones: [
    { id: 'stalls', name: 'Stalls', sortOrder: 1, priceCents: 3500 },
    { id: 'balcony', name: 'Balcony', sortOrder: 2, priceCents: 2000 },
  ],
}

function row(label: string, zoneId: string, count: number, booked: number[] = []): SeatView[] {
  return Array.from({ length: count }, (_, index) => ({
    id: `${label}${index + 1}`.toLowerCase(),
    row: label,
    number: index + 1,
    zoneId,
    status: booked.includes(index + 1) ? 'BOOKED' : 'AVAILABLE',
  }))
}

/** 15 мест, 14 свободных: хватает, чтобы дойти до лимита в 10 и попробовать одиннадцатое. */
export function seats(bookedIds: string[] = []): SeatView[] {
  return [...row('A', 'stalls', 6, [2]), ...row('B', 'stalls', 6), ...row('J', 'balcony', 3)].map((seat) =>
    bookedIds.includes(seat.id) ? { ...seat, status: 'BOOKED' } : seat,
  )
}
