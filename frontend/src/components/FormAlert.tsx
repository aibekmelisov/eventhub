/** Общая ошибка формы над кнопкой: «Invalid email or password», 429, сбой сервера с requestId. */
export function FormAlert({ message, requestId }: { message?: string; requestId?: string }) {
  if (!message) {
    return null
  }
  return (
    <div role="alert" className="rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-800">
      <p>{message}</p>
      {requestId && <p className="mt-1 text-xs text-red-700">Request ID: {requestId}</p>}
    </div>
  )
}
