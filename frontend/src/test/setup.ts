import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach, vi } from 'vitest'

// Без globals: true Testing Library не убирает отрисованное сама — чистим после каждого теста.
afterEach(() => {
  cleanup()
  vi.restoreAllMocks()
})

// ScrollRestoration прокручивает окно, а в jsdom прокрутки нет.
window.scrollTo = () => {}
