import { useRef, type KeyboardEvent } from 'react'
import type { SeatView, ZoneWithPrice } from '../../api/types.ts'
import { formatMoney } from '../../lib/format.ts'
import { isSelectable, seatAriaLabel, seatName, type SeatState } from './seats.ts'

interface SeatMapProps {
  zones: ZoneWithPrice[]
  seats: SeatView[]
  selected: ReadonlySet<string>
  /** Карта только для просмотра: прошедший показ (раздел 7, «Состояния экранов»). */
  readOnly: boolean
  onToggle: (seat: SeatView) => void
}

interface Row {
  label: string
  seats: SeatView[]
}

const ARROWS: Record<string, [number, number]> = {
  ArrowLeft: [0, -1],
  ArrowRight: [0, 1],
  ArrowUp: [-1, 0],
  ArrowDown: [1, 0],
}

/**
 * Карта мест (раздел 7): сетка по зонам, строка — ряд, ячейка — место с подписью вроде A12.
 * Состояние читается по значку и тексту, а не только по цвету: свободное — контур, занятое — штриховка и ×,
 * выбранное — заливка и ✓. Tab переходит между местами, Enter и Space переключают выбор (обычная кнопка),
 * стрелки двигают фокус по сетке, пропуская недоступные места.
 */
export function SeatMap({ zones, seats, selected, readOnly, onToggle }: SeatMapProps) {
  const buttons = useRef(new Map<string, HTMLButtonElement>())
  const zoneById = new Map(zones.map((zone) => [zone.id, zone]))
  const sections = [...zones]
    .sort((a, b) => a.sortOrder - b.sortOrder || a.name.localeCompare(b.name))
    .map((zone) => ({ zone, rows: groupRows(seats.filter((seat) => seat.zoneId === zone.id)) }))
    .filter((section) => section.rows.length > 0)
  // Все ряды подряд, через зоны: стрелка вниз из последнего ряда партера ведёт в первый ряд балкона.
  const grid = sections.flatMap((section) => section.rows.map((row) => row.seats))

  const enabled = (seat: SeatView) => !readOnly && isSelectable(seat, zoneById.get(seat.zoneId))

  function stateOf(seat: SeatView): SeatState {
    const zone = zoneById.get(seat.zoneId)
    if (seat.status === 'BOOKED') return 'booked'
    if (zone?.priceCents == null) return 'unpriced'
    return selected.has(seat.id) ? 'selected' : 'available'
  }

  function handleKeyDown(event: KeyboardEvent<HTMLButtonElement>, seat: SeatView) {
    const arrow = ARROWS[event.key]
    if (!arrow) {
      return
    }
    event.preventDefault()
    const target = neighbour(grid, seat.id, arrow, enabled)
    if (target) {
      buttons.current.get(target.id)?.focus()
    }
  }

  return (
    <div className="space-y-6">
      {sections.map(({ zone, rows }) => (
        <section key={zone.id} aria-labelledby={`zone-${zone.id}`}>
          <h3 id={`zone-${zone.id}`} className="font-semibold">
            {zone.name}{' '}
            <span className="font-normal text-slate-600">
              · {zone.priceCents == null ? 'not on sale' : formatMoney(zone.priceCents)}
            </span>
          </h3>
          {/* Широкий зал прокручивается внутри своей рамки, а не всей страницей. */}
          <div className="mt-2 space-y-1.5 overflow-x-auto pb-1">
            {rows.map((row) => (
              <div key={row.label} className="flex items-center gap-1.5">
                <span aria-hidden="true" className="w-6 shrink-0 text-right text-xs font-semibold text-slate-500">
                  {row.label}
                </span>
                {row.seats.map((seat) => {
                  const state = stateOf(seat)
                  return (
                    <button
                      key={seat.id}
                      ref={(element) => {
                        if (element) buttons.current.set(seat.id, element)
                        else buttons.current.delete(seat.id)
                      }}
                      type="button"
                      disabled={!enabled(seat)}
                      aria-pressed={state === 'selected'}
                      aria-label={seatAriaLabel(seat, zone, state)}
                      onClick={() => onToggle(seat)}
                      onKeyDown={(event) => handleKeyDown(event, seat)}
                      className={`flex h-9 min-w-11 shrink-0 items-center justify-center gap-0.5 rounded px-1 text-xs font-medium focus:outline-none focus-visible:ring-2 focus-visible:ring-sky-600 focus-visible:ring-offset-1 ${SEAT_CLASSES[state]}`}
                    >
                      <span aria-hidden="true">{SEAT_ICONS[state]}</span>
                      {seatName(seat)}
                    </button>
                  )
                })}
              </div>
            ))}
          </div>
        </section>
      ))}
    </div>
  )
}

const SEAT_CLASSES: Record<SeatState, string> = {
  available: 'border-2 border-slate-500 bg-white text-slate-900 hover:bg-slate-100 disabled:hover:bg-white',
  selected: 'border-2 border-slate-900 bg-slate-900 text-white',
  booked:
    'border border-slate-300 text-slate-500 bg-[repeating-linear-gradient(45deg,#e2e8f0_0,#e2e8f0_3px,#ffffff_3px,#ffffff_7px)]',
  unpriced: 'border border-dashed border-slate-300 bg-white text-slate-400',
}

const SEAT_ICONS: Record<SeatState, string> = {
  available: '',
  selected: '✓',
  booked: '×',
  unpriced: '–',
}

/** Места зоны по рядам в порядке сервера (ряд, номер). */
function groupRows(seats: SeatView[]): Row[] {
  const rows: Row[] = []
  for (const seat of seats) {
    let row = rows.find((candidate) => candidate.label === seat.row)
    if (!row) {
      row = { label: seat.row, seats: [] }
      rows.push(row)
    }
    row.seats.push(seat)
  }
  for (const row of rows) {
    row.seats.sort((a, b) => a.number - b.number)
  }
  return rows
}

/**
 * Куда перейти стрелкой. По горизонтали — ближайшее доступное место в ряду; по вертикали — в соседнем ряду
 * (или дальше, если там всё занято) доступное место, ближайшее по позиции в ряду.
 */
function neighbour(
  grid: SeatView[][],
  seatId: string,
  [rowStep, columnStep]: [number, number],
  enabled: (seat: SeatView) => boolean,
): SeatView | undefined {
  const rowIndex = grid.findIndex((row) => row.some((seat) => seat.id === seatId))
  if (rowIndex < 0) {
    return undefined
  }
  const column = grid[rowIndex].findIndex((seat) => seat.id === seatId)
  if (columnStep !== 0) {
    const row = grid[rowIndex]
    for (let c = column + columnStep; c >= 0 && c < row.length; c += columnStep) {
      if (enabled(row[c])) return row[c]
    }
    return undefined
  }
  for (let r = rowIndex + rowStep; r >= 0 && r < grid.length; r += rowStep) {
    const candidates = grid[r]
      .map((seat, index) => ({ seat, distance: Math.abs(index - column) }))
      .filter(({ seat }) => enabled(seat))
      .sort((a, b) => a.distance - b.distance)
    if (candidates.length > 0) return candidates[0].seat
  }
  return undefined
}
