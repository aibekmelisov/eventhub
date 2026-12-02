import { QueryClient } from '@tanstack/react-query'
import { ApiError } from './client.ts'

/**
 * Общий клиент TanStack Query. Ошибки 4xx (нет входа, нет прав, не найдено, неверные данные) повторять незачем —
 * ответ не изменится; сетевые сбои и 5xx повторяются один раз.
 */
export const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: (failureCount, error) =>
        !(error instanceof ApiError && error.status >= 400 && error.status < 500) && failureCount < 1,
      refetchOnWindowFocus: false,
    },
  },
})
