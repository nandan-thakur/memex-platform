import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { AppShell } from '../AppShell';
import { searchApi, type SearchHit } from '../search';
import { aiApi, type HybridHit } from '../ai';
import { spacesApi, type Space } from '../documents';

export function SearchPage() {
  const [params, setParams] = useSearchParams();
  const navigate = useNavigate();
  const [q, setQ] = useState(params.get('q') ?? '');
  const [space, setSpace] = useState('');
  const [spaces, setSpaces] = useState<Space[]>([]);
  const [hits, setHits] = useState<SearchHit[] | null>(null);
  const [error, setError] = useState(false);
  const [hybrid, setHybrid] = useState(false);
  const [hybridHits, setHybridHits] = useState<HybridHit[] | null>(null);

  useEffect(() => {
    spacesApi.list().then(setSpaces).catch(() => undefined);
  }, []);

  useEffect(() => {
    const query = params.get('q') ?? '';
    setQ(query);
    if (!query.trim()) { setHits(null); return; }
    setError(false);
    if (hybrid) {
      setHits(null);
      aiApi.hybrid(query)
        .then((r) => setHybridHits(r.results))
        .catch(() => setError(true));
    } else {
      setHybridHits(null);
      searchApi.search(query, space || null)
        .then(setHits)
        .catch(() => setError(true));
    }
  }, [params, space, hybrid]);

  function submit(e: React.FormEvent) {
    e.preventDefault();
    setParams(q.trim() ? { q } : {});
  }

  return (
    <AppShell>
      <main className="search-page">
        <form className="search-bar" onSubmit={submit}>
          <input
            className="search-input"
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="Search documents..."
            autoFocus
          />
          <label className="hybrid-toggle">
            <input type="checkbox" checked={hybrid} onChange={(e) => setHybrid(e.target.checked)} />
            AI hybrid
          </label>
          <select className="search-filter" value={space} onChange={(e) => setSpace(e.target.value)}>
            <option value="">All spaces</option>
            {spaces.map((s) => <option key={s.id} value={s.name}>{s.name}</option>)}
          </select>
        </form>
        {error && <p className="form-error">Search service unavailable.</p>}
        {hits && hits.length === 0 && <p className="muted">No documents match.</p>}
        {hybridHits && hybridHits.length === 0 && <p className="muted">No documents match.</p>}
        <ul className="search-results">
          {hybridHits?.map((h) => (
            <li key={h.documentId}>
              <button className="search-hit" onClick={() => navigate(`/docs/${h.documentId}`)}>
                <span className="search-hit-title">{h.title}</span>
                <span className="search-hit-snippet" dangerouslySetInnerHTML={{ __html: h.snippetHtml }} />
                <span className="search-hit-meta">
                  {h.foundBy.map((f) => <em key={f} className={`foundby foundby-${f}`}>{f}</em>)}
                </span>
              </button>
            </li>
          ))}
        </ul>
        <ul className="search-results">
          {hits?.map((h) => (
            <li key={h.documentId}>
              <button className="search-hit" onClick={() => navigate(`/docs/${h.documentId}`)}>
                {/* Server escapes the text and only adds <mark> tags. */}
                <span className="search-hit-title" dangerouslySetInnerHTML={{ __html: h.titleHighlight }} />
                <span className="search-hit-snippet" dangerouslySetInnerHTML={{ __html: h.snippet }} />
                <span className="search-hit-meta">
                  {h.ownerName}{h.spaceName ? ` · ${h.spaceName}` : ''} · {new Date(h.updatedAt).toLocaleDateString()}
                </span>
              </button>
            </li>
          ))}
        </ul>
      </main>
    </AppShell>
  );
}
