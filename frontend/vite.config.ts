import tailwindcss from '@tailwindcss/vite'
import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), tailwindcss()],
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
})
