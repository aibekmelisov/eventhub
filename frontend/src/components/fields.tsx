import { useId, type ComponentProps, type ReactNode } from 'react'

const controlClass =
  'mt-1 block w-full rounded-md border bg-white px-3 py-2 text-slate-900 shadow-sm focus:outline-none focus:ring-2 focus:ring-slate-900'

interface FieldFrameProps {
  id: string
  label: string
  hint?: string
  error?: string
  className?: string
  children: ReactNode
}

/** Подпись, подсказка и ошибка под полем. Ошибка — текстом, а не только красной рамкой (NFR-5). */
function FieldFrame({ id, label, hint, error, className, children }: FieldFrameProps) {
  return (
    <div className={className}>
      <label htmlFor={id} className="block text-sm font-medium text-slate-700">
        {label}
      </label>
      {children}
      {hint && (
        <p id={`${id}-hint`} className="mt-1 text-sm text-slate-500">
          {hint}
        </p>
      )}
      {error && (
        <p id={`${id}-error`} className="mt-1 text-sm text-red-700">
          {error}
        </p>
      )}
    </div>
  )
}

/** aria-describedby связывает поле с подсказкой и ошибкой: читалка экрана прочитает их вместе с полем. */
function describedBy(id: string, hint?: string, error?: string) {
  const ids = [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean)
  return ids.length > 0 ? ids.join(' ') : undefined
}

type TextFieldProps = ComponentProps<'input'> & { label: string; hint?: string; error?: string }

export function TextField({ label, hint, error, className, ...input }: TextFieldProps) {
  const id = useId()
  return (
    <FieldFrame id={id} label={label} hint={hint} error={error} className={className}>
      <input
        id={id}
        {...input}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, hint, error)}
        className={`${controlClass} ${error ? 'border-red-600' : 'border-slate-300'}`}
      />
    </FieldFrame>
  )
}

type SelectFieldProps = ComponentProps<'select'> & { label: string; hint?: string; error?: string }

export function SelectField({ label, hint, error, className, children, ...select }: SelectFieldProps) {
  const id = useId()
  return (
    <FieldFrame id={id} label={label} hint={hint} error={error} className={className}>
      <select
        id={id}
        {...select}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, hint, error)}
        className={`${controlClass} ${error ? 'border-red-600' : 'border-slate-300'}`}
      >
        {children}
      </select>
    </FieldFrame>
  )
}

type TextAreaFieldProps = ComponentProps<'textarea'> & { label: string; hint?: string; error?: string }

export function TextAreaField({ label, hint, error, className, ...textarea }: TextAreaFieldProps) {
  const id = useId()
  return (
    <FieldFrame id={id} label={label} hint={hint} error={error} className={className}>
      <textarea
        id={id}
        rows={4}
        {...textarea}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(id, hint, error)}
        className={`${controlClass} ${error ? 'border-red-600' : 'border-slate-300'}`}
      />
    </FieldFrame>
  )
}
