import { useCallback, useEffect, useState } from 'react';
import { useAuth } from '@memex/auth-client';
import { usersApi, type ManagedUser, type Role } from '../api';

const ROLES: Role[] = ['ADMIN', 'EDITOR', 'VIEWER'];

function when(iso: string | null) {
  return iso ? new Date(iso).toLocaleString() : 'never';
}

export function UsersPage() {
  const { user: me } = useAuth();
  const [users, setUsers] = useState<ManagedUser[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [query, setQuery] = useState('');
  const [busy, setBusy] = useState<string | null>(null);

  const load = useCallback(() => {
    usersApi.list().then(setUsers).catch((e: Error) => setError(e.message));
  }, []);
  useEffect(load, [load]);

  async function act(id: string, fn: () => Promise<ManagedUser>) {
    setBusy(id);
    setError(null);
    try {
      const updated = await fn();
      setUsers((list) => list?.map((u) => (u.id === updated.id ? updated : u)) ?? null);
    } catch (e) {
      // e.g. "cannot demote the last active admin": show the server's reason.
      setError(e instanceof Error ? e.message : 'Update failed');
      load();
    } finally {
      setBusy(null);
    }
  }

  if (!users) return error ? <p className="form-error" role="alert">{error}</p> : <p className="muted">Loading users...</p>;

  const shown = users.filter((u) =>
    `${u.email} ${u.displayName}`.toLowerCase().includes(query.trim().toLowerCase()));

  return (
    <div>
      <div className="admin-head">
        <h2>Users</h2>
        <input className="search-input" placeholder="Filter by name or email" aria-label="Filter users"
          value={query} onChange={(e) => setQuery(e.target.value)} />
      </div>
      {error && <p className="form-error" role="alert">{error}</p>}
      <table className="admin-table">
        <thead>
          <tr><th>User</th><th>Role</th><th>Status</th><th>Last sign-in</th><th>Joined</th><th /></tr>
        </thead>
        <tbody>
          {shown.map((u) => {
            const self = u.id === me?.id;
            return (
              <tr key={u.id} className={u.disabled ? 'row-disabled' : undefined}>
                <td><strong>{u.displayName}</strong><br /><span className="muted">{u.email}</span></td>
                <td>
                  <select value={u.role} disabled={busy === u.id} aria-label={`Role for ${u.email}`}
                    onChange={(e) => act(u.id, () => usersApi.setRole(u.id, e.target.value as Role))}>
                    {ROLES.map((r) => <option key={r} value={r}>{r.toLowerCase()}</option>)}
                  </select>
                </td>
                <td>{u.disabled ? <span className="pill pill-off">disabled</span> : <span className="pill">active</span>}</td>
                <td className="muted">{when(u.lastLoginAt)}</td>
                <td className="muted">{new Date(u.createdAt).toLocaleDateString()}</td>
                <td>
                  <button className="theme-toggle" disabled={busy === u.id || (self && !u.disabled)}
                    title={self ? 'You cannot disable your own account' : undefined}
                    onClick={() => act(u.id, () => usersApi.setDisabled(u.id, !u.disabled))}>
                    {u.disabled ? 'Enable' : 'Disable'}
                  </button>
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
      {shown.length === 0 && <p className="muted">No users match.</p>}
    </div>
  );
}
