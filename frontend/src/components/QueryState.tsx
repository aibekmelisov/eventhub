import type { ReactNode } from 'react'
import { ApiError } from '../api/client.ts'
import { ErrorState } from './ErrorState.tsx'
import { Loading } from './Loading.tsx'
import { NotFound } from './NotFound.tsx'

interface QueryLike<T> {
  data: T | undefined
  error: unknown
  isPending: boolean
  isError: boolean
  refetch: () => unknown
}

interface QueryStateProps<T> {
  query: QueryLike<T | null>
  notFound: { title: string; backTo: string; backLabel: string }
  children: (data: T) => ReactNode
}

/** Загрузка, 404, сбой с Try again — или содержимое. null от запроса тоже значит «не найдено». */
export function QueryState<T>({ query, notFound, children }: QueryStateProps<T>) {
  if (query.isPending) {
    return <Loading />
  }
  if (query.isError) {
    if (query.error instanceof ApiError && query.error.status === 404) {
      return <NotFound {...notFound} />
    }
    return <ErrorState error={query.error} onRetry={() => void query.refetch()} />
  }
  if (query.data === null || query.data === undefined) {
    return <NotFound {...notFound} />
  }
  return children(query.data)
}
