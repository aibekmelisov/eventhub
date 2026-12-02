/** Значение текстового поля формы; пустая строка, если поля нет. */
export function formText(data: FormData, name: string): string {
  const value = data.get(name)
  return typeof value === 'string' ? value : ''
}
