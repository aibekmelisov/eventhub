/**
 * Тонкая обёртка над fetch для API EventHub (раздел 5): JSON туда и обратно, cookie сессии отправляется
 * автоматически (тот же адрес — запросы /api идут через прокси Vite или с того же сервера Spring Boot).
 */

/** Тело любой ошибки API: {"code", "message", "details", "requestId"} (раздел 5, «Формат ошибки»). */
export interface ApiErrorBody {
  code: string
  message: string
  details?: unknown
  requestId?: string
}

/** Ошибка запроса к API: HTTP-статус и код из тела, например 409 SEAT_UNAVAILABLE. */
export class ApiError extends Error {
  readonly status: number
  readonly code: string
  readonly details?: unknown
  readonly requestId?: string

  constructor(status: number, body: ApiErrorBody) {
    super(body.message)
    this.name = 'ApiError'
    this.status = status
    this.code = body.code
    this.details = body.details
    this.requestId = body.requestId
  }
}

export async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  headers.set('Accept', 'application/json')
  if (init.body !== undefined && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }

  const response = await fetch(path, { ...init, headers, credentials: 'same-origin' })

  if (!response.ok) {
    throw new ApiError(response.status, await errorBody(response))
  }
  // 204 No Content (например, выход) — тела нет.
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

/** Тело ошибки в нашем формате; если сервер недоступен или ответил не JSON — общая ошибка. */
async function errorBody(response: Response): Promise<ApiErrorBody> {
  try {
    return (await response.json()) as ApiErrorBody
  } catch {
    return { code: 'INTERNAL', message: 'Something went wrong' }
  }
}
