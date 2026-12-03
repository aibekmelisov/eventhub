import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query'
import { meQueryKey } from './auth.ts'
import { ApiError } from './client.ts'

/**
 * Общий клиент TanStack Query. Ошибки 4xx (нет входа, нет прав, не найдено, неверные данные) повторять незачем —
 * ответ не изменится; сетевые сбои и 5xx повторяются один раз.
 */
export function createQueryClient(): QueryClient {
  const client: QueryClient = new QueryClient({
    // 401 на любом запросе: сессия истекла. Пользователь становится гостем, и защищённый маршрут
    // уводит на /login с возвратом на этот адрес (раздел 7, «Обработка ошибок»).
    queryCache: new QueryCache({ onError: (error) => resetSessionOn401(client, error) }),
    mutationCache: new MutationCache({ onError: (error) => resetSessionOn401(client, error) }),
    defaultOptions: {
      queries: {
        retry: (failureCount, error) =>
          !(error instanceof ApiError && error.status >= 400 && error.status < 500) && failureCount < 1,
        refetchOnWindowFocus: false,
      },
    },
  })
  return client
}

function resetSessionOn401(client: QueryClient, error: unknown) {
  // Неверный пароль на входе — тоже 401, но тогда пользователь и так гость.
  if (error instanceof ApiError && error.status === 401 && client.getQueryData(meQueryKey)) {
    client.setQueryData(meQueryKey, null)
  }
}

export const queryClient = createQueryClient()
