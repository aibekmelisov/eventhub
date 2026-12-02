import { ApiError } from '../api/client.ts'

/** Сбой загрузки (500, сеть): «Something went wrong», кнопка Try again и мелко requestId для поддержки (раздел 7). */
export function ErrorState({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  const requestId = error instanceof ApiError ? error.requestId : undefined
  return (
    <div role="alert" className="rounded-lg border border-red-200 bg-red-50 p-6 text-center">
      <p className="font-medium text-red-800">Something went wrong</p>
      <button
        type="button"
        onClick={onRetry}
        className="mt-4 rounded-md bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700"
      >
        Try again
      </button>
      {requestId && <p className="mt-3 text-xs text-red-700">Request ID: {requestId}</p>}
    </div>
  )
}
