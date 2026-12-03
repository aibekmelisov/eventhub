import { apiFetch } from './client.ts'
import type { PageResponse } from './types.ts'

/** Адрес с параметрами запроса; пустые значения пропускаются. */
export function withQuery(path: string, params: Record<string, string | number | undefined>): string {
  const query = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== '') {
      query.set(key, String(value))
    }
  }
  const search = query.toString()
  return search ? `${path}?${search}` : path
}

/**
 * Запись из списка по id. В API нет отдельного GET для события организатора и зала администратора,
 * поэтому список читается страницами по 100 (максимум сервера), пока запись не найдётся.
 */
export async function findInPages<T extends { id: string }>(path: string, id: string): Promise<T | null> {
  for (let page = 1; ; page++) {
    const response = await apiFetch<PageResponse<T>>(withQuery(path, { page, limit: 100 }))
    const found = response.items.find((item) => item.id === id)
    if (found) {
      return found
    }
    if (page * response.limit >= response.total) {
      return null
    }
  }
}

export function jsonBody(value: unknown): RequestInit['body'] {
  return JSON.stringify(value)
}
