import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ApiError, apiFetch } from './client.ts'
import type { CurrentUser } from './types.ts'

/** Вход, регистрация, выход и текущий пользователь (раздел 5, «Аутентификация и профиль»). */

export const meQueryKey = ['me'] as const

export interface LoginInput {
  email: string
  password: string
}

export interface RegisterInput extends LoginInput {
  name: string
}

/** Текущий пользователь или null. 401 на /api/me — это гость, а не ошибка. */
export async function fetchMe(): Promise<CurrentUser | null> {
  try {
    return await apiFetch<CurrentUser>('/api/me')
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) {
      return null
    }
    throw error
  }
}

export function login(input: LoginInput): Promise<CurrentUser> {
  return apiFetch<CurrentUser>('/api/auth/login', { method: 'POST', body: JSON.stringify(input) })
}

/** Регистрация покупателя; сервер сразу ставит cookie сессии, как при входе. */
export function register(input: RegisterInput): Promise<CurrentUser> {
  return apiFetch<CurrentUser>('/api/auth/register', { method: 'POST', body: JSON.stringify(input) })
}

/** Выход. 401 значит, что сессия уже истекла, — пользователь и так вышел. */
export async function logout(): Promise<void> {
  try {
    await apiFetch<void>('/api/auth/logout', { method: 'POST' })
  } catch (error) {
    if (!(error instanceof ApiError && error.status === 401)) {
      throw error
    }
  }
}

/**
 * Кто вошёл: CurrentUser, null для гостя, undefined пока идёт запрос.
 * Сессия меняется только входом, регистрацией и выходом, а они сами обновляют этот кэш, поэтому staleTime бесконечный.
 */
export function useMe() {
  return useQuery({ queryKey: meQueryKey, queryFn: fetchMe, staleTime: Infinity })
}

export function useLogin() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: login,
    onSuccess: (user) => queryClient.setQueryData(meQueryKey, user),
  })
}

export function useRegister() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: register,
    onSuccess: (user) => queryClient.setQueryData(meQueryKey, user),
  })
}

export function useLogout() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: logout,
    onSuccess: () => queryClient.setQueryData(meQueryKey, null),
  })
}
