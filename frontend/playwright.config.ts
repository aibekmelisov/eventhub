import { defineConfig, devices } from '@playwright/test'

/**
 * E2E-тесты (раздел 10) против уже запущенного приложения: docker compose up --build → http://localhost:8080.
 * Другой адрес — через E2E_BASE_URL. Сервер Playwright сам не поднимает.
 */
export default defineConfig({
  testDir: './e2e',
  // Тесты делят одну базу и одни показы: по одному, чтобы не мешать друг другу местами.
  fullyParallel: false,
  workers: 1,
  retries: 0,
  reporter: [['list'], ['html', { open: 'never' }]],
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:8080',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
})
