import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { configDefaults, defineConfig } from 'vitest/config'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
  build: {
    // Сборка ложится в статику сервера: Spring Boot отдаёт интерфейс сам, с того же адреса, что и API (раздел 7).
    // Папка в .gitignore — её содержимое всегда пересобирается из исходников.
    outDir: '../backend/src/main/resources/static',
    // Папка вне frontend/, поэтому очистку перед сборкой надо разрешить явно: иначе копятся старые файлы с хешами.
    emptyOutDir: true,
  },
  server: {
    proxy: {
      // Во время разработки браузер ходит только на этот сервер (localhost:5173), а запросы /api Vite пересылает
      // в Spring Boot. Для браузера это один адрес, поэтому cookie сессии работает без настройки CORS (раздел 7).
      '/api': {
        target: 'http://localhost:8080',
        // Не включать: с changeOrigin: true Vite подменит заголовок Host на localhost:8080, а Origin браузера
        // останется http://localhost:5173. OriginCheckFilter на сервере сочтёт запрос чужим и ответит 403
        // на вход и на все изменяющие запросы. Без подмены Host и Origin совпадают.
        changeOrigin: false,
      },
    },
  },
  test: {
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    css: false,
    // e2e/*.spec.ts — тесты Playwright против запущенного приложения, не Vitest.
    exclude: [...configDefaults.exclude, 'e2e/**'],
  },
})
