import { describe, expect, it } from 'vitest'
import { utcToZonedInput, zonedInputToUtc } from './zonedTime.ts'

describe('venue time zone in the organizer form', () => {
  it('converts local venue time to UTC and back', () => {
    expect(zonedInputToUtc('2026-12-11T19:00', 'Asia/Bishkek')).toBe('2026-12-11T13:00:00Z')
    expect(zonedInputToUtc('2026-12-19T18:00', 'Asia/Almaty')).toBe('2026-12-19T13:00:00Z')
    expect(utcToZonedInput('2026-12-11T13:00:00Z', 'Asia/Bishkek')).toBe('2026-12-11T19:00')
  })

  it('handles daylight saving time', () => {
    // Берлин: зимой UTC+1, летом UTC+2.
    expect(zonedInputToUtc('2027-01-15T20:00', 'Europe/Berlin')).toBe('2027-01-15T19:00:00Z')
    expect(zonedInputToUtc('2027-07-15T20:00', 'Europe/Berlin')).toBe('2027-07-15T18:00:00Z')
  })

  it('rejects an empty value', () => {
    expect(zonedInputToUtc('', 'Asia/Bishkek')).toBeNull()
  })
})
