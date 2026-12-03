/** Статус события в кабинетах: скрыто администратором, опубликовано или черновик. */
export function eventStatus(event: { published: boolean; hiddenByAdmin: boolean }): string {
  if (event.hiddenByAdmin) return 'Hidden by administrator'
  return event.published ? 'Published' : 'Draft'
}
