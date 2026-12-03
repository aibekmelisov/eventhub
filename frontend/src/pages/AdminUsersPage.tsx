import { useSearchParams } from 'react-router'
import { useAdminUsers, useChangeRole } from '../api/admin.ts'
import { formErrors } from '../api/formErrors.ts'
import { ROLE_LABELS, ROLES, type AdminUserView, type Role } from '../api/types.ts'
import { ErrorState } from '../components/ErrorState.tsx'
import { FormAlert } from '../components/FormAlert.tsx'
import { Loading } from '../components/Loading.tsx'
import { Pagination } from '../components/Pagination.tsx'
import { pageFrom, pageHref } from '../lib/pages.ts'
import { SelectField } from '../components/fields.tsx'
import { table, td, th } from '../components/ui.ts'
import { formatTimestamp } from '../lib/format.ts'

/**
 * /admin/users — пользователи с фильтром по роли и смена роли (раздел 7). Роль ADMIN не выдаётся
 * и не меняется (раздел 8), поэтому у администраторов переключателя нет, а в списке ролей нет ADMIN.
 */
export function AdminUsersPage() {
  const [params, setParams] = useSearchParams()
  const rawRole = params.get('role') ?? ''
  const role: Role | '' = (ROLES as readonly string[]).includes(rawRole) ? (rawRole as Role) : ''
  const page = pageFrom(params)
  const users = useAdminUsers(role, page)
  const changeRole = useChangeRole()
  const error = changeRole.error ? formErrors(changeRole.error, []) : undefined

  return (
    <section>
      <title>Users · Admin · EventHub</title>
      <h1 className="text-2xl font-bold">Users</h1>
      <div className="mt-6 max-w-xs">
        <SelectField
          label="Role"
          name="role"
          value={role}
          onChange={(change) => setParams(change.target.value ? { role: change.target.value } : {})}
        >
          <option value="">All roles</option>
          {ROLES.map((value) => (
            <option key={value} value={value}>
              {ROLE_LABELS[value]}
            </option>
          ))}
        </SelectField>
      </div>
      <div className="mt-6 space-y-4">
        <FormAlert message={error?.form} requestId={error?.requestId} />
        {users.isPending ? (
          <Loading label="Loading users…" />
        ) : users.isError ? (
          <ErrorState error={users.error} onRetry={() => void users.refetch()} />
        ) : users.data.items.length === 0 ? (
          <p className="text-slate-600">No users with this role.</p>
        ) : (
          <>
            <div className="overflow-x-auto rounded-lg border border-slate-200 bg-white">
              <table className={table}>
                <thead>
                  <tr>
                    <th className={th}>Name</th>
                    <th className={th}>Email</th>
                    <th className={th}>Role</th>
                    <th className={th}>Registered</th>
                  </tr>
                </thead>
                <tbody>
                  {users.data.items.map((user) => (
                    <tr key={user.id}>
                      <td className={td}>{user.name}</td>
                      <td className={`${td} break-all`}>{user.email}</td>
                      <td className={td}>
                        <RoleCell user={user} pending={changeRole.isPending} onChange={(next) => changeRole.mutate({ id: user.id, role: next })} />
                      </td>
                      <td className={td}>{formatTimestamp(user.createdAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination
              page={page}
              totalPages={Math.ceil(users.data.total / users.data.limit)}
              hrefFor={(target) => pageHref('/admin/users', params, target)}
            />
          </>
        )}
      </div>
    </section>
  )
}

function RoleCell({ user, pending, onChange }: { user: AdminUserView; pending: boolean; onChange: (role: Role) => void }) {
  if (user.role === 'ADMIN') {
    return <span>{ROLE_LABELS.ADMIN}</span>
  }
  return (
    <select
      aria-label={`Role of ${user.name}`}
      value={user.role}
      disabled={pending}
      onChange={(change) => onChange(change.target.value as Role)}
      className="rounded-md border border-slate-300 bg-white px-2 py-1"
    >
      <option value="CUSTOMER">{ROLE_LABELS.CUSTOMER}</option>
      <option value="ORGANIZER">{ROLE_LABELS.ORGANIZER}</option>
    </select>
  )
}
