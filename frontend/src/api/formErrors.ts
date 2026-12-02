import { ApiError } from './client.ts'

/** Ошибка отправки формы, разобранная для показа: что вывести под полями, а что — над кнопкой. */
export interface FormErrors {
  /** Ошибки под полями: из details.fields (400 VALIDATION_FAILED) и 409 EMAIL_TAKEN. */
  fields: Partial<Record<string, string>>
  /** Общее сообщение формы, например «Invalid email or password» или 429. */
  form?: string
  /** Для 500 и сбоев сети: сообщение выводится общее, а requestId — мелко, для поддержки (раздел 7). */
  requestId?: string
}

export const NO_FORM_ERRORS: FormErrors = { fields: {} }

const SOMETHING_WENT_WRONG = 'Something went wrong. Please try again.'

/**
 * Разбирает ошибку запроса формы. fieldNames — поля, которые есть на форме: ошибку поля, которого на форме нет,
 * некуда вывести, поэтому тогда показывается общее сообщение сервера.
 */
export function formErrors(error: unknown, fieldNames: readonly string[]): FormErrors {
  if (!(error instanceof ApiError)) {
    // fetch бросает TypeError, если сервер недоступен.
    return { fields: {}, form: SOMETHING_WENT_WRONG }
  }
  if (error.code === 'EMAIL_TAKEN') {
    return { fields: { email: error.message } }
  }
  if (error.status >= 500 && error.code !== 'SERVER_BUSY') {
    return { fields: {}, form: SOMETHING_WENT_WRONG, requestId: error.requestId }
  }
  const fields = invalidFields(error.details)
  const fieldsOnForm = Object.keys(fields).filter((name) => fieldNames.includes(name))
  if (fieldsOnForm.length > 0 && fieldsOnForm.length === Object.keys(fields).length) {
    return { fields }
  }
  return { fields, form: error.message }
}

/** details.fields: [{"field": "email", "message": "must be a well-formed email address"}, ...]. */
function invalidFields(details: unknown): Partial<Record<string, string>> {
  const result: Partial<Record<string, string>> = {}
  if (typeof details !== 'object' || details === null || !('fields' in details) || !Array.isArray(details.fields)) {
    return result
  }
  for (const item of details.fields as unknown[]) {
    if (typeof item !== 'object' || item === null || !('field' in item) || !('message' in item)) {
      continue
    }
    const { field, message } = item
    if (typeof field !== 'string' || typeof message !== 'string') {
      continue
    }
    // У поля может быть несколько нарушений сразу, например пустое имя: «must not be blank» и длина 2–80.
    const text = message.charAt(0).toUpperCase() + message.slice(1)
    const previous = result[field]
    result[field] = previous ? `${previous}. ${text}` : text
  }
  return result
}
