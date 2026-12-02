import { useRef, type SubmitEvent } from 'react'
import { Link, Navigate, useLocation } from 'react-router'
import { useMe, useRegister } from '../api/auth.ts'
import { formErrors, NO_FORM_ERRORS } from '../api/formErrors.ts'
import { FormAlert } from '../components/FormAlert.tsx'
import { TextField } from '../components/fields.tsx'
import { useFocusFirstInvalid } from '../components/useFocusFirstInvalid.ts'
import { returnPath } from '../features/auth/returnTo.ts'
import { formText } from '../lib/forms.ts'

const FIELDS = ['name', 'email', 'password'] as const

/**
 * /register — регистрация покупателя. Сервер сразу выполняет вход, поэтому дальше — как после входа:
 * на адрес, откуда пришли, иначе /events. Ошибки полей и 409 EMAIL_TAKEN — под полями.
 */
export function RegisterPage() {
  const location = useLocation()
  const me = useMe()
  const registerMutation = useRegister()
  const formRef = useRef<HTMLFormElement>(null)
  useFocusFirstInvalid(formRef, registerMutation.error, FIELDS)

  if (me.data) {
    return <Navigate to={returnPath(location.state)} replace />
  }

  const errors = registerMutation.error ? formErrors(registerMutation.error, FIELDS) : NO_FORM_ERRORS

  function handleSubmit(event: SubmitEvent<HTMLFormElement>) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    registerMutation.mutate({
      name: formText(data, 'name'),
      email: formText(data, 'email'),
      password: formText(data, 'password'),
    })
  }

  return (
    <section className="mx-auto max-w-sm">
      <title>Register · EventHub</title>
      <h1 className="text-2xl font-bold">Create an account</h1>
      <form ref={formRef} onSubmit={handleSubmit} noValidate className="mt-6 space-y-4">
        <FormAlert message={errors.form} requestId={errors.requestId} />
        <TextField label="Name" name="name" autoComplete="name" error={errors.fields.name} />
        <TextField label="Email" name="email" type="email" autoComplete="email" error={errors.fields.email} />
        <TextField
          label="Password"
          name="password"
          type="password"
          autoComplete="new-password"
          hint="At least 8 characters."
          error={errors.fields.password}
        />
        <button
          type="submit"
          disabled={registerMutation.isPending}
          className="w-full rounded-md bg-slate-900 px-4 py-2 font-medium text-white hover:bg-slate-700 disabled:opacity-60"
        >
          {registerMutation.isPending ? 'Creating account…' : 'Create account'}
        </button>
      </form>
      <p className="mt-6 text-sm text-slate-600">
        Already have an account?{' '}
        <Link to="/login" state={location.state} className="font-medium text-slate-900 underline">
          Log in
        </Link>
      </p>
    </section>
  )
}
