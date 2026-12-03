/** Номер страницы из адреса: целое больше 1, иначе первая. */
export function pageFrom(params: URLSearchParams): number {
  const page = Number(params.get('page'))
  return Number.isInteger(page) && page > 1 ? page : 1
}

/** Ссылка на страницу с теми же параметрами адреса. */
export function pageHref(pathname: string, params: URLSearchParams, page: number): string {
  const next = new URLSearchParams(params)
  if (page > 1) {
    next.set('page', String(page))
  } else {
    next.delete('page')
  }
  const search = next.toString()
  return search ? `${pathname}?${search}` : pathname
}
