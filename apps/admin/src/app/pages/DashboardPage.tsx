import { useEffect, useState } from 'react';
import { dashboardApi, type Overview } from '../api';
import { BarChart, BreakdownBars, seriesFor } from '../charts';

export function DashboardPage() {
  const [data, setData] = useState<Overview | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [days, setDays] = useState(30);

  useEffect(() => {
    setData(null);
    dashboardApi.overview(days).then(setData).catch((e: Error) => setError(e.message));
  }, [days]);

  if (error) return <p className="form-error" role="alert">Could not load the dashboard: {error}</p>;
  if (!data) return <p className="muted">Loading analytics...</p>;

  const { identity } = data;
  return (
    <div>
      <div className="admin-head">
        <h2>Dashboard</h2>
        <label className="muted">
          Window{' '}
          <select value={days} onChange={(e) => setDays(Number(e.target.value))} aria-label="Window">
            <option value={7}>7 days</option>
            <option value={30}>30 days</option>
            <option value={90}>90 days</option>
          </select>
        </label>
      </div>

      <div className="stat-grid">
        <Stat label="Users" value={identity.users} hint={`${identity.disabledUsers} disabled`} />
        <Stat label="Documents" value={identity.documents} hint={`${identity.spaces} spaces`} />
        <Stat label="Logins" value={data.totalsByType['LOGIN'] ?? 0} hint={`last ${data.days} days`} />
        <Stat label="Searches" value={data.totalsByType['SEARCH'] ?? 0} hint={`last ${data.days} days`} />
        <Stat label="AI questions" value={data.totalsByType['AI_ASK'] ?? 0} hint={`last ${data.days} days`} />
        <Stat label="Edits recorded" value={data.totalsByType['DOC_UPSERT'] ?? 0} hint={`last ${data.days} days`} />
      </div>

      <div className="chart-grid">
        <BarChart data={identity.signupsByDay} label="Signups per day (last 30 days)" />
        <BarChart data={identity.documentsByDay} label="Documents created per day (last 30 days)" />
        <BarChart data={data.activeUsersByDay} label="Active users per day (distinct logins)" color="#6f42c1" />
        <BarChart data={seriesFor(data.activity, 'SEARCH')} label="Searches per day" color="#1a7f37" />
        <BreakdownBars label="Users by role" entries={Object.entries(identity.usersByRole)} />
        <BreakdownBars label="Events by type" entries={Object.entries(data.totalsByType)} />
        <BreakdownBars label="Top authors" entries={identity.topAuthors.map((a) => [a.name, a.documents])} />
      </div>
    </div>
  );
}

function Stat({ label, value, hint }: { label: string; value: number; hint: string }) {
  return (
    <div className="stat-card">
      <span className="stat-label">{label}</span>
      <strong className="stat-value">{value}</strong>
      <span className="muted">{hint}</span>
    </div>
  );
}
