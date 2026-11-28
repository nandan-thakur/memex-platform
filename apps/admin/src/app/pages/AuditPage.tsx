import { useEffect, useState } from 'react';
import { usersApi, type AuditEntry } from '../api';

export function AuditPage() {
  const [rows, setRows] = useState<AuditEntry[] | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    usersApi.audit().then(setRows).catch((e: Error) => setError(e.message));
  }, []);

  if (error) return <p className="form-error" role="alert">{error}</p>;
  if (!rows) return <p className="muted">Loading audit log...</p>;
  return (
    <div>
      <div className="admin-head"><h2>Audit log</h2></div>
      {rows.length === 0 && <p className="muted">No admin actions recorded yet.</p>}
      <table className="admin-table">
        <thead><tr><th>When</th><th>Admin</th><th>Action</th><th>Target</th><th>Detail</th></tr></thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.id}>
              <td className="muted">{new Date(r.createdAt).toLocaleString()}</td>
              <td>{r.actorEmail}</td>
              <td><span className="pill">{r.action.toLowerCase().replace('_', ' ')}</span></td>
              <td>{r.targetEmail}</td>
              <td className="muted">{r.detail ?? ''}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
