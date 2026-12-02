import { useRef, type SubmitEvent } from 'react'
import { Link, Navigate, useLocation } from 'react-router'
import { useLogin, useMe } from '../api/auth.ts'
import { formErrors, NO_FORM_ERRORS } from '../api/formErrors.ts'
import { FormAlert } from '../components/FormAlert.tsx'
import { TextField } from '../components/fields.tsx'
import { useFocusFirstInvalid } from '../components/useFocusFirstInvalid.ts'
import { returnPath } from '../features/auth/returnTo.ts'
import { formText } from '../lib/forms.ts'

const FIELDS = ['email', 'password'] as const

/** /login — вход. После входа — на адрес, откуда пришли, иначе /events. */
export function LoginPage() {
  const location = useLocation()
  const me = useMe()
  const loginMutation = useLogin()
  const formRef = useRef<HTMLFormElement>(null)
  useFocusFirstInvalid(formRef, loginMutation.error, FIELDS)

  // Вошёл — только что или раньше: уходим на исходный адрес; replace убирает форму входа из истории,
  // чтобы «Назад» не возвращал на неё.
  if (me.data) {
    return <Navigate to={returnPath(location.state)} replace />
  }

  const errors = loginMutation.error ? formErrors(loginMutation.error, FIELDS) : NO_FORM_ERRORS

  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    loginMutation.mutate({ email: formText(data, 'email'), password: formText(data, 'password') })
  }

  return (
    <section className="mx-auto max-w-sm">
      <title>Log in · EventHub</title>
      <h1 className="text-2xl font-bold">Log in</h1>
      {/* noValidate: проверяет сервер, его ошибки выводятся под полями. */}
      <form ref={formRef} onSubmit={handleSubmit} noValidate className="mt-6 space-y-4">
        <FormAlert message={errors.form} requestId={errors.requestId} />
        <TextField label="Email" name="email" type="email" autoComplete="email" error={errors.fields.email} />
        <TextField
          label="Password"
          name="password"
          type="password"
          autoComplete="current-password"
          error={errors.fields.password}
        />
        <button
          type="submit"
          disabled={loginMutation.isPending}
          className="w-full rounded-md bg-slate-900 px-4 py-2 font-medium text-white hover:bg-slate-700 disabled:opacity-60"
        >
          {loginMutation.isPending ? 'Logging in…' : 'Log in'}
        </button>
      </form>
      <p className="mt-6 text-sm text-slate-600">
        No account yet?{' '}
        <Link to="/register" state={location.state} className="font-medium text-slate-900 underline">
          Register
        </Link>
      </p>
    </section>
  )
}
