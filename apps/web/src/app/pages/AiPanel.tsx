import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { askStream, type AiSource } from '../ai';

export function AiPanel({ onClose }: { onClose: () => void }) {
  const navigate = useNavigate();
  const [question, setQuestion] = useState('');
  const [asking, setAsking] = useState(false);
  const [answer, setAnswer] = useState('');
  const [sources, setSources] = useState<AiSource[]>([]);
  const [provider, setProvider] = useState('');
  const [error, setError] = useState('');

  function ask(e: React.FormEvent) {
    e.preventDefault();
    if (!question.trim() || asking) return;
    setAsking(true);
    setAnswer('');
    setSources([]);
    setError('');
    setProvider('');
    askStream(question.trim(), {
      onSources: setSources,
      onToken: (t) => setAnswer((a) => a + t),
      onDone: (p) => { setProvider(p); setAsking(false); },
      onError: (m) => { setError(m); setAsking(false); },
    });
  }

  return (
    <aside className="history-panel ai-panel">
      <div className="history-head">
        <h2>Ask Memex</h2>
        <button className="back-button" onClick={onClose}>Close</button>
      </div>
      <form className="ai-ask-form" onSubmit={ask}>
        <input
          className="search-input"
          value={question}
          onChange={(e) => setQuestion(e.target.value)}
          placeholder="Ask across your documents..."
        />
        <button className="button-primary button-inline" type="submit" disabled={asking}>
          {asking ? 'Asking...' : 'Ask'}
        </button>
      </form>
      {error && <p className="form-error">{error}</p>}
      {answer && (
        <div className="ai-answer">
          <p className="ai-answer-text">{answer}</p>
          {provider && <p className="muted ai-provider">provider: {provider}</p>}
        </div>
      )}
      {sources.length > 0 && (
        <div className="ai-sources">
          <p className="muted">Sources</p>
          <ul className="history-list">
            {sources.map((s) => (
              <li key={s.n}>
                <button className="version-row" onClick={() => navigate(`/docs/${s.documentId}`)}>
                  <span className="version-no">[{s.n}]</span>
                  <span className="version-meta">{s.title} — {s.snippet.slice(0, 80)}...</span>
                </button>
              </li>
            ))}
          </ul>
        </div>
      )}
    </aside>
  );
}
