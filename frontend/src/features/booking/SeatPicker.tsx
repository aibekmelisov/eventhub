import { useState } from 'react'
import type { PerformanceDetails, SeatView } from '../../api/types.ts'
import { primaryButton } from '../../components/ui.ts'
import { formatMoney } from '../../lib/format.ts'
import { SeatMap } from './SeatMap.tsx'
import { isSelectable, MAX_SEATS, seatName } from './seats.ts'

interface SeatPickerProps {
  performance: PerformanceDetails
  seats: SeatView[]
  /** Выбор, с которым открыть карту: например, после 409 на оформлении — без занятых мест. */
  initialSelectedIds?: string[]
  readOnly: boolean
  /** Почему нельзя бронировать, хотя карта открыта (например, вошёл организатор). */
  bookingBlockedReason?: string
  onContinue: (seatIds: string[]) => void
}

/**
 * Выбор мест: карта, панель выбранных мест с итогом и кнопка перехода к оформлению.
 * Выбор живёт в состоянии React и сбрасывается после входа или перезагрузки — осознанное упрощение (раздел 7).
 */
export function SeatPicker({
  performance,
  seats,
  initialSelectedIds = [],
  readOnly,
  bookingBlockedReason,
  onContinue,
}: SeatPickerProps) {
  const [selectedIds, setSelectedIds] = useState(initialSelectedIds)
  const [limitMessage, setLimitMessage] = useState<string>()

  const zoneById = new Map(performance.zones.map((zone) => [zone.id, zone]))
  const seatById = new Map(seats.map((seat) => [seat.id, seat]))
  // Место, которое стало занятым после перезапроса карты, из выбора выпадает само.
  const selectedSeats = selectedIds
    .map((id) => seatById.get(id))
    .filter((seat): seat is SeatView => seat !== undefined && isSelectable(seat, zoneById.get(seat.zoneId)))
  const selected = new Set(selectedSeats.map((seat) => seat.id))
  const total = selectedSeats.reduce((sum, seat) => sum + (zoneById.get(seat.zoneId)?.priceCents ?? 0), 0)

  function toggle(seat: SeatView) {
    if (selected.has(seat.id)) {
      setSelectedIds(selectedSeats.filter((other) => other.id !== seat.id).map((other) => other.id))
      setLimitMessage(undefined)
      return
    }
    if (selectedSeats.length >= MAX_SEATS) {
      setLimitMessage(`You can select up to ${MAX_SEATS} seats per booking.`)
      return
    }
    setSelectedIds([...selectedSeats.map((other) => other.id), seat.id])
    setLimitMessage(undefined)
  }

  const count = selectedSeats.length
  const summary =
    count === 0 ? 'No seats selected' : `${count} ${count === 1 ? 'seat' : 'seats'} selected, total ${formatMoney(total)}`

  return (
    <div className="grid gap-6 lg:grid-cols-[1fr_18rem]">
      <div className="min-w-0 rounded-lg border border-slate-200 bg-white p-4 shadow-sm">
        <Legend />
        <div className="mt-4">
          <SeatMap
            zones={performance.zones}
            seats={seats}
            selected={selected}
            readOnly={readOnly}
            onToggle={toggle}
          />
        </div>
      </div>

      {!readOnly && (
        <aside aria-label="Selected seats" className="h-fit rounded-lg border border-slate-200 bg-white p-4 shadow-sm lg:sticky lg:top-4">
          <h2 className="font-semibold">Your selection</h2>
          {/* Число мест и сумма объявляются читалке экрана при каждом изменении (раздел 7). */}
          <p aria-live="polite" className="mt-2 text-sm text-slate-700">
            {summary}
          </p>
          <div role="alert" className="text-sm text-red-700">
            {limitMessage && <p className="mt-2">{limitMessage}</p>}
          </div>
          {count > 0 && (
            <ul className="mt-3 space-y-1 text-sm">
              {selectedSeats.map((seat) => {
                const zone = zoneById.get(seat.zoneId)
                return (
                  <li key={seat.id} className="flex justify-between gap-2">
                    <span>
                      {seatName(seat)} · {zone?.name}
                    </span>
                    <span>{formatMoney(zone?.priceCents ?? 0)}</span>
                  </li>
                )
              })}
            </ul>
          )}
          {count > 0 && (
            <p className="mt-3 flex justify-between border-t border-slate-200 pt-3 font-semibold">
              <span>Total</span>
              <span>{formatMoney(total)}</span>
            </p>
          )}
          {bookingBlockedReason && <p className="mt-3 text-sm text-slate-600">{bookingBlockedReason}</p>}
          <button
            type="button"
            className={`mt-4 w-full ${primaryButton}`}
            disabled={count === 0 || bookingBlockedReason !== undefined}
            onClick={() => onContinue(selectedSeats.map((seat) => seat.id))}
          >
            Continue to checkout
          </button>
        </aside>
      )}
    </div>
  )
}

function Legend() {
  const item = 'flex items-center gap-1.5'
  const box = 'flex h-6 w-8 items-center justify-center rounded text-xs'
  return (
    <ul aria-label="Legend" className="flex flex-wrap gap-4 text-sm text-slate-700">
      <li className={item}>
        <span aria-hidden="true" className={`${box} border-2 border-slate-500 bg-white`} />
        Available
      </li>
      <li className={item}>
        <span
          aria-hidden="true"
          className={`${box} border border-slate-300 bg-[repeating-linear-gradient(45deg,#e2e8f0_0,#e2e8f0_3px,#ffffff_3px,#ffffff_7px)] text-slate-500`}
        >
          ×
        </span>
        Booked
      </li>
      <li className={item}>
        <span aria-hidden="true" className={`${box} border-2 border-slate-900 bg-slate-900 text-white`}>
          ✓
        </span>
        Selected
      </li>
    </ul>
  )
}
