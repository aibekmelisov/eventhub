import { useEffect, type RefObject } from 'react'
import { formErrors } from '../api/formErrors.ts'

/**
 * После неудачной отправки ставит фокус на первое поле с ошибкой: читалка экрана прочитает поле вместе с ошибкой
 * (aria-describedby), а с клавиатуры можно сразу исправлять. Эффект идёт после отрисовки, когда текст ошибки уже на месте.
 */
export function useFocusFirstInvalid(
  formRef: RefObject<HTMLFormElement | null>,
  error: unknown,
  fieldNames: readonly string[],
) {
  useEffect(() => {
    if (!error) {
      return
    }
    const { fields } = formErrors(error, fieldNames)
    const first = fieldNames.find((name) => fields[name])
    const element = first ? formRef.current?.elements.namedItem(first) : null
    if (element instanceof HTMLElement) {
      element.focus()
    }
  }, [formRef, error, fieldNames])
}
