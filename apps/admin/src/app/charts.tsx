import type { DayCount } from './api';

/** Dependency-free SVG bar chart for a daily series. Dense input (a value per day) is expected. */
export function BarChart({ data, label, color = 'var(--accent)' }: { data: DayCount[]; label: string; color?: string }) {
  const width = 560;
  const height = 140;
  const pad = 22;
  const max = Math.max(1, ...data.map((d) => d.count));
  const slot = (width - pad * 2) / Math.max(1, data.length);
  return (
    <figure className="chart">
      <figcaption>{label}</figcaption>
      <svg viewBox={`0 0 ${width} ${height}`} role="img" aria-label={label}>
        <line x1={pad} x2={width - pad} y1={height - pad} y2={height - pad} stroke="var(--border)" />
        {data.map((d, i) => {
          const h = ((height - pad * 2) * d.count) / max;
          return (
            <rect key={d.day} x={pad + i * slot + 1} y={height - pad - h} width={Math.max(1, slot - 2)} height={h}
              rx={2} fill={color}>
              <title>{`${d.day}: ${d.count}`}</title>
            </rect>
          );
        })}
        <text x={pad} y={height - 6} className="chart-axis">{data[0]?.day.slice(5) ?? ''}</text>
        <text x={width - pad} y={height - 6} textAnchor="end" className="chart-axis">{data.at(-1)?.day.slice(5) ?? ''}</text>
        <text x={pad} y={12} className="chart-axis">max {max}</text>
      </svg>
    </figure>
  );
}

/** Horizontal bars for a small label -> count map. */
export function BreakdownBars({ entries, label }: { entries: [string, number][]; label: string }) {
  const max = Math.max(1, ...entries.map(([, n]) => n));
  return (
    <figure className="chart">
      <figcaption>{label}</figcaption>
      {entries.length === 0 && <p className="muted">No data yet.</p>}
      <ul className="breakdown">
        {entries.map(([name, n]) => (
          <li key={name}>
            <span className="breakdown-name">{name}</span>
            <span className="breakdown-bar"><i style={{ width: `${(n / max) * 100}%` }} /></span>
            <span className="breakdown-n">{n}</span>
          </li>
        ))}
      </ul>
    </figure>
  );
}

/** Sum a day/type series for one event type into a dense day series. */
export function seriesFor(activity: { day: string; type: string; count: number }[], type: string): DayCount[] {
  return activity.filter((a) => a.type === type).map((a) => ({ day: a.day, count: a.count }));
}
