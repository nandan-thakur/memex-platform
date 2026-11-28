import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { useState as useSearchState } from 'react';
import { AiPanel } from './AiPanel';
import { documentsApi, spacesApi, type MemexDocument, type Space } from '../documents';
import { useAuth } from '../auth';
import { AppShell } from '../AppShell';

function formatWhen(iso: string) {
  const date = new Date(iso);
  const days = Math.floor((Date.now() - date.getTime()) / 86_400_000);
  if (days <= 0) return 'today';
  if (days === 1) return 'yesterday';
  if (days < 30) return `${days} days ago`;
  return date.toLocaleDateString();
}

export function CataloguePage() {
  const [searchText, setSearchText] = useSearchState('');
  const [showAi, setShowAi] = useSearchState(false);
  const navigate = useNavigate();
  const { user } = useAuth();
  const [documents, setDocuments] = useState<MemexDocument[]>([]);
  const [spaces, setSpaces] = useState<Space[]>([]);
  const [activeSpace, setActiveSpace] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [addingSpace, setAddingSpace] = useState(false);
  const [spaceName, setSpaceName] = useState('');

  const canWrite = user?.role !== 'VIEWER';

  const reload = useCallback(async (spaceId: string | null) => {
    const [docs, sps] = await Promise.all([documentsApi.list(spaceId), spacesApi.list()]);
    setDocuments(docs);
    setSpaces(sps);
    setLoading(false);
  }, []);

  useEffect(() => {
    reload(activeSpace).catch(() => setLoading(false));
  }, [activeSpace, reload]);

  async function newDocument() {
    const doc = await documentsApi.create('Untitled', activeSpace);
    navigate(`/docs/${doc.id}`);
  }

  async function newSpace(event: FormEvent) {
    event.preventDefault();
    if (!spaceName.trim()) return;
    const space = await spacesApi.create(spaceName.trim());
    setSpaceName('');
    setAddingSpace(false);
    setSpaces((s) => [...s, space]);
  }

  async function removeDocument(id: string, title: string) {
    if (!window.confirm(`Delete "${title}"?`)) return;
    await documentsApi.remove(id);
    setDocuments((docs) => docs.filter((d) => d.id !== id));
  }

  return (
    <AppShell>
      <div className="catalogue" style={showAi ? { paddingRight: 340 } : undefined}>
        <aside className="catalogue-sidebar">
          <button
            className={`space-item ${activeSpace === null ? 'active' : ''}`}
            onClick={() => setActiveSpace(null)}
          >
            All documents
          </button>
          {spaces.map((s) => (
            <button
              key={s.id}
              className={`space-item ${activeSpace === s.id ? 'active' : ''}`}
              onClick={() => setActiveSpace(s.id)}
            >
              {s.name}
            </button>
          ))}
          {canWrite && (
            addingSpace ? (
              <form onSubmit={newSpace} className="space-form">
                <input
                  autoFocus
                  placeholder="Space name"
                  value={spaceName}
                  onChange={(e) => setSpaceName(e.target.value)}
                  onBlur={() => !spaceName.trim() && setAddingSpace(false)}
                />
              </form>
            ) : (
              <button className="space-add" onClick={() => setAddingSpace(true)}>+ New space</button>
            )
          )}
        </aside>
        <main className="catalogue-main">
          <form className="search-bar catalogue-search" onSubmit={(e) => { e.preventDefault(); if (searchText.trim()) navigate(`/search?q=${encodeURIComponent(searchText.trim())}`); }}>
            <input className="search-input" value={searchText} onChange={(e) => setSearchText(e.target.value)} placeholder="Search documents..." />
          </form>
          <div className="catalogue-header">
            <h1>{activeSpace ? spaces.find((s) => s.id === activeSpace)?.name : 'All documents'}</h1>
            <button className="back-button ask-ai-toggle" onClick={() => setShowAi((v) => !v)}>{showAi ? "Close AI" : "Ask AI"}</button>
            {canWrite && <button className="button-primary button-inline" onClick={newDocument}>New document</button>}
          </div>
          {loading ? (
            <p className="muted">Loading...</p>
          ) : documents.length === 0 ? (
            <p className="muted">No documents yet. {canWrite && 'Create your first one.'}</p>
          ) : (
            <ul className="doc-list">
              {documents.map((d) => (
                <li key={d.id} className="doc-row" onClick={() => navigate(`/docs/${d.id}`)}>
                  <div className="doc-row-main">
                    <span className="doc-title">{d.title}</span>
                    <span className="doc-snippet">{d.contentText.slice(0, 90) || 'Empty document'}</span>
                  </div>
                  <div className="doc-row-meta">
                    <span>{d.ownerName}</span>
                    <span>{formatWhen(d.updatedAt)}</span>
                    {canWrite && (
                      <button
                        className="doc-delete"
                        title="Delete"
                        onClick={(e) => { e.stopPropagation(); removeDocument(d.id, d.title); }}
                      >
                        x
                      </button>
                    )}
                  </div>
                </li>
              ))}
            </ul>
          )}
        </main>
      {showAi && <AiPanel onClose={() => setShowAi(false)} />}
      </div>
    </AppShell>
  );
}
