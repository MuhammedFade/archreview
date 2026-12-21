import { useCallback, useEffect, useState } from 'react';
import { ErrorNotice, PageHeader, Spinner } from '../../components/ui';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { ROLE_LABELS } from '../../lib/format';

export default function UsersAdmin() {
  const { user: me } = useAuth();
  const [users, setUsers] = useState(null);
  const [error, setError] = useState(null);
  const load = useCallback(() => api.users().then(setUsers).catch(setError), []);
  useEffect(() => {
    load();
  }, [load]);

  return (
    <>
      <PageHeader title="People" subtitle="Reviewers can pick up and decide reviews. Admins also manage the checklist and people." />
      <ErrorNotice error={error} onDismiss={() => setError(null)} />
      {!users ? <Spinner /> : (
        <div className="card overflow-hidden">
          <table className="min-w-full divide-y divide-slate-200 text-sm">
            <thead className="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wide text-slate-500">
              <tr><th className="px-4 py-3">Name</th><th className="px-4 py-3">Email</th><th className="px-4 py-3">Role</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {users.map((u) => (
                <tr key={u.id}>
                  <td className="px-4 py-3 font-medium">{u.displayName}</td>
                  <td className="px-4 py-3 text-slate-600">{u.email}</td>
                  <td className="px-4 py-3">
                    <select className="input w-auto !py-1 text-sm" aria-label={`Role for ${u.displayName}`} value={u.role}
                      disabled={u.id === me.id}
                      onChange={async (e) => {
                        try {
                          await api.changeRole(u.id, e.target.value);
                          load();
                        } catch (err) {
                          setError(err);
                        }
                      }}>
                      {Object.entries(ROLE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
                    </select>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
