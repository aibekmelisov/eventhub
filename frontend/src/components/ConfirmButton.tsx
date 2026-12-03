import { useState } from 'react'
import { dangerButton, secondaryButton } from './ui.ts'

interface ConfirmButtonProps {
  label: string
  question: string
  confirmLabel: string
  onConfirm: () => void
  pending?: boolean
  disabled?: boolean
}

/** Необратимое действие в два шага: кнопка, затем вопрос с подтверждением — без системного окна confirm(). */
export function ConfirmButton({ label, question, confirmLabel, onConfirm, pending, disabled }: ConfirmButtonProps) {
  const [asking, setAsking] = useState(false)
  if (!asking) {
    return (
      <button type="button" className={dangerButton} disabled={disabled || pending} onClick={() => setAsking(true)}>
        {label}
      </button>
    )
  }
  return (
    <div role="group" aria-label={question} className="flex flex-wrap items-center gap-3">
      <span className="text-sm font-medium">{question}</span>
      <button
        type="button"
        className={dangerButton}
        disabled={pending}
        onClick={() => {
          onConfirm()
          setAsking(false)
        }}
      >
        {confirmLabel}
      </button>
      <button type="button" className={secondaryButton} onClick={() => setAsking(false)}>
        Keep
      </button>
    </div>
  )
}
