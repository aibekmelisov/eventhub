import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { performance, seats } from '../../test/fixtures.ts'
import { SeatPicker } from './SeatPicker.tsx'

function renderPicker(props: Partial<Parameters<typeof SeatPicker>[0]> = {}) {
  const onContinue = vi.fn()
  render(<SeatPicker performance={performance} seats={seats()} readOnly={false} onContinue={onContinue} {...props} />)
  return { onContinue, user: userEvent.setup() }
}

const seat = (label: string) => screen.getByRole('button', { name: new RegExp(`^${label},`) })

describe('SeatPicker', () => {
  it('labels every seat with row, number, zone, price and state', () => {
    renderPicker()
    expect(screen.getByRole('button', { name: 'Row A, seat 1, Stalls, 35 EUR, available' })).toBeEnabled()
    expect(screen.getByRole('button', { name: 'Row J, seat 2, Balcony, 20 EUR, available' })).toBeEnabled()
    expect(screen.getByRole('button', { name: 'Row A, seat 2, Stalls, 35 EUR, booked' })).toBeDisabled()
  })

  it('does not select a booked seat', async () => {
    const { user } = renderPicker()
    await user.click(seat('Row A, seat 2'))
    expect(seat('Row A, seat 2')).toHaveAccessibleName('Row A, seat 2, Stalls, 35 EUR, booked')
    expect(screen.getByText('No seats selected')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Continue to checkout' })).toBeDisabled()
  })

  it('updates the total and announces it as seats are selected and released', async () => {
    const { user, onContinue } = renderPicker()
    await user.click(seat('Row A, seat 1'))
    await user.click(seat('Row J, seat 1'))

    expect(seat('Row A, seat 1')).toHaveAccessibleName('Row A, seat 1, Stalls, 35 EUR, selected')
    expect(seat('Row A, seat 1')).toHaveAttribute('aria-pressed', 'true')
    const summary = screen.getByText('2 seats selected, total €55.00')
    expect(summary).toHaveAttribute('aria-live', 'polite')

    await user.click(seat('Row J, seat 1'))
    expect(screen.getByText('1 seat selected, total €35.00')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Continue to checkout' }))
    expect(onContinue).toHaveBeenCalledWith(['a1'])
  })

  it('moves focus with arrows, skipping booked seats, and toggles with Enter and Space', async () => {
    const { user } = renderPicker()
    seat('Row A, seat 1').focus()

    await user.keyboard('{ArrowRight}')
    expect(seat('Row A, seat 3')).toHaveFocus() // A2 занято — фокус перескакивает

    await user.keyboard('{Enter}')
    expect(seat('Row A, seat 3')).toHaveAccessibleName('Row A, seat 3, Stalls, 35 EUR, selected')
    await user.keyboard(' ')
    expect(seat('Row A, seat 3')).toHaveAccessibleName('Row A, seat 3, Stalls, 35 EUR, available')

    await user.keyboard('{ArrowDown}')
    expect(seat('Row B, seat 3')).toHaveFocus()
    // Из последнего ряда партера — в ряд балкона, к ближайшему месту.
    await user.keyboard('{ArrowDown}')
    expect(seat('Row J, seat 3')).toHaveFocus()
    await user.keyboard('{ArrowLeft}{ArrowUp}')
    expect(seat('Row B, seat 2')).toHaveFocus()
    // Вверх в ряд A на позицию занятого A2 — ближайшее свободное.
    await user.keyboard('{ArrowUp}')
    expect(seat('Row A, seat 1')).toHaveFocus()
  })

  it('refuses the 11th seat with a message and keeps ten', async () => {
    const { user } = renderPicker()
    const ten = ['Row A, seat 1', 'Row A, seat 3', 'Row A, seat 4', 'Row A, seat 5', 'Row A, seat 6',
      'Row B, seat 1', 'Row B, seat 2', 'Row B, seat 3', 'Row B, seat 4', 'Row B, seat 5']
    for (const label of ten) {
      await user.click(seat(label))
    }
    expect(screen.getByText('10 seats selected, total €350.00')).toBeInTheDocument()

    await user.click(seat('Row J, seat 1'))
    expect(screen.getByRole('alert')).toHaveTextContent('You can select up to 10 seats per booking.')
    expect(seat('Row J, seat 1')).toHaveAccessibleName('Row J, seat 1, Balcony, 20 EUR, available')
    expect(screen.getByText('10 seats selected, total €350.00')).toBeInTheDocument()

    // Освободили место — сообщение уходит, одиннадцатое теперь десятое.
    await user.click(seat('Row A, seat 1'))
    expect(screen.getByRole('alert')).toBeEmptyDOMElement()
    await user.click(seat('Row J, seat 1'))
    expect(screen.getByText('10 seats selected, total €335.00')).toBeInTheDocument()
  })

  it('is read-only for a performance that has started', () => {
    renderPicker({ readOnly: true })
    expect(seat('Row A, seat 1')).toBeDisabled()
    expect(screen.queryByRole('button', { name: 'Continue to checkout' })).not.toBeInTheDocument()
  })

  it('drops a selected seat that became booked', () => {
    render(
      <SeatPicker
        performance={performance}
        seats={seats(['a3'])}
        initialSelectedIds={['a1', 'a3']}
        readOnly={false}
        onContinue={() => {}}
      />,
    )
    expect(seat('Row A, seat 1')).toHaveAccessibleName('Row A, seat 1, Stalls, 35 EUR, selected')
    expect(seat('Row A, seat 3')).toHaveAccessibleName('Row A, seat 3, Stalls, 35 EUR, booked')
    expect(screen.getByText('1 seat selected, total €35.00')).toBeInTheDocument()
  })
})
