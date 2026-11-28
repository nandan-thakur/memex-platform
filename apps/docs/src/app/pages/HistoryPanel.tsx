import { useEffect, useState } from 'react';
import { versionsApi, type VersionDetail, type VersionSummary } from '../versions';

interface Props {
  documentId: string;
  onClose: () => void;
  /** Restore hands the historical plain text back to the editor, which saves it as a new version. */
  onRestore: (contentText: string) => void;
}

export function HistoryPanel({ documentId, onClose, onRestore }: Props) {
  const [versions, setVersions] = useState<VersionSummary[] | null>(null);
  const [selected, setSelected] = useState<VersionDetail | null>(null);
  const [error, setError] = useState(false);

  useEffect(() => {
    versionsApi.list(documentId).then(setVersions).catch(() => setError(true));
  }, [documentId]);

  function open(versionNo: number) {
    versionsApi.detail(documentId, versionNo).then(setSelected).catch(() => setError(true));
  }

  return (
    <aside className="history-panel">
      <div className="history-head">
        <h2>Version history</h2>
        <button className="back-button" onClick={onClose}>Close</button>
      </div>
      {error && <p className="form-error">Version service unavailable.</p>}
      {!versions && !error && <p className="muted">Loading...</p>}
      {versions?.length === 0 && <p className="muted">No versions yet. They appear after the first save.</p>}
      <ul className="history-list">
        {versions?.map((v) => (
          <li key={v.versionNo}>
            <button
              className={`version-row${selected?.versionNo === v.versionNo ? ' version-row-active' : ''}`}
              onClick={() => open(v.versionNo)}
            >
              <span className="version-no">v{v.versionNo}</span>
              <span className="version-meta">
                {v.authorName} · {new Date(v.createdAt).toLocaleString()}
              </span>
              {(v.added > 0 || v.removed > 0) && (
                <span className="version-stats">
                  {v.added > 0 && <em className="stat-add">+{v.added}</em>}
                  {v.removed > 0 && <em className="stat-del">-{v.removed}</em>}
                </span>
              )}
            </button>
          </li>
        ))}
      </ul>
      {selected && (
        <div className="version-detail">
          <div className="history-head">
            <h3>v{selected.versionNo}: {selected.title}</h3>
            <button className="button-primary button-inline" onClick={() => onRestore(selected.contentText)}>
              Restore
            </button>
          </div>
          <p className="muted">Changes from v{selected.versionNo - 1 < 1 ? 0 : selected.versionNo - 1}:</p>
          <pre className="diff-view">
            {selected.opsVsPrevious
              .filter((op) => op.t !== '=')
              .map((op, i) => (
                <span key={i} className={op.t === '+' ? 'diff-add' : 'diff-del'}>
                  {op.t === '+' ? '+ ' : '- '}{op.s}{'\n'}
                </span>
              ))}
            {selected.opsVsPrevious.every((op) => op.t === '=') && (
              <span className="muted">No content change in this version.</span>
            )}
          </pre>
          <p className="muted">Full content at v{selected.versionNo}:</p>
          <pre className="version-content">{selected.contentText || '(empty)'}</pre>
        </div>
      )}
    </aside>
  );
}
