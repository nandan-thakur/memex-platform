import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { EditorContent, useEditor } from '@tiptap/react';
import StarterKit from '@tiptap/starter-kit';
import { documentsApi, type MemexDocument } from '../documents';
import { versionsApi } from '../versions';
import { aiApi } from '../ai';
import { useAuth } from '../auth';
import { AppShell } from '../AppShell';
import { HistoryPanel } from './HistoryPanel';

type SaveState = 'saved' | 'dirty' | 'saving' | 'conflict';

const AUTOSAVE_DELAY_MS = 1200;

export function EditorPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [doc, setDoc] = useState<MemexDocument | null>(null);
  const [title, setTitle] = useState('');
  const [saveState, setSaveState] = useState<SaveState>('saved');
  const [notFound, setNotFound] = useState(false);
  const [showHistory, setShowHistory] = useState(false);
  const [summary, setSummary] = useState('');
  const [summarizing, setSummarizing] = useState(false);
  const { user } = useAuth();
  const saveTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  // The version we last confirmed on the server. Guards the autosave against
  // silently writing over a newer copy (the server enforces it with 409 too).
  const versionRef = useRef(0);
  // Autosave timers outlive renders; read the title through a ref so a save
  // never goes out with a stale (or empty) title from an old closure.
  const titleRef = useRef('');

  const editor = useEditor({
    extensions: [StarterKit],
    content: '',
    onUpdate: () => {
      setSaveState('dirty');
      scheduleSave();
    },
  });

  const save = useCallback(async () => {
    if (!editor || !id) return;
    setSaveState('saving');
    const snapshot = {
      id,
      version: versionRef.current,
      spaceId: doc?.spaceId ?? null,
    } as MemexDocument;
    try {
      const updated = await documentsApi.update(
        { ...snapshot, title: titleRef.current } as MemexDocument,
        titleRef.current,
        JSON.stringify(editor.getJSON()),
        editor.getText(),
      );
      versionRef.current = updated.version;
      setDoc(updated);
      setSaveState('saved');
      // History write is best-effort: a version-service outage must not block editing.
      versionsApi
        .record(id, updated.title, editor.getText(), user?.displayName ?? 'Unknown')
        .catch(() => undefined);
    } catch (e) {
      if (e instanceof Error && e.message.includes('409')) {
        setSaveState('conflict');
      } else {
        setSaveState('dirty');
      }
    }
  }, [editor, id, title, doc?.spaceId, user?.displayName]);

  const scheduleSave = useCallback(() => {
    if (saveTimer.current) clearTimeout(saveTimer.current);
    saveTimer.current = setTimeout(save, AUTOSAVE_DELAY_MS);
  }, [save]);

  useEffect(() => {
    if (!id || !editor) return;
    documentsApi.get(id)
      .then((d) => {
        setDoc(d);
        setTitle(d.title);
        titleRef.current = d.title;
        versionRef.current = d.version;
        editor.commands.setContent(JSON.parse(d.contentJson));
      })
      .catch(() => setNotFound(true));
  }, [id, editor]);

  useEffect(() => () => {
    if (saveTimer.current) clearTimeout(saveTimer.current);
  }, []);

  async function reloadLatest() {
    if (!id || !editor) return;
    const fresh = await documentsApi.get(id);
    setDoc(fresh);
    setTitle(fresh.title);
    titleRef.current = fresh.title;
    versionRef.current = fresh.version;
    editor.commands.setContent(JSON.parse(fresh.contentJson));
    setSaveState('saved');
  }

  function restoreText(contentText: string) {
    if (!editor) return;
    const paragraphs = contentText.split('\n').map((line) => ({
      type: 'paragraph',
      content: line ? [{ type: 'text', text: line }] : undefined,
    }));
    editor.commands.setContent({ type: 'doc', content: paragraphs });
    setSaveState('dirty');
    scheduleSave();
    setShowHistory(false);
  }

  if (notFound) {
    return (
      <AppShell>
        <main className="editor-missing">
          <p className="muted">Document not found.</p>
          <button className="theme-toggle" onClick={() => navigate('/')}>Back to catalogue</button>
        </main>
      </AppShell>
    );
  }

  return (
    <AppShell>
      <div className="editor-with-history">
      <div className="editor-page">
        <div className="editor-toolbar">
          <button className="back-button" onClick={() => navigate('/')}>← Catalogue</button>
          <button
            className="back-button summarize-toggle"
            disabled={summarizing}
            onClick={() => {
              if (!id) return;
              setSummarizing(true);
              setSummary('');
              aiApi.summarizeDocument(id)
                .then((r) => setSummary(r.summary))
                .catch(() => setSummary('AI service unavailable.'))
                .finally(() => setSummarizing(false));
            }}
          >
            {summarizing ? 'Summarizing...' : 'Summarize'}
          </button>
          <button className="back-button history-toggle" onClick={() => setShowHistory((v) => !v)}>
            {showHistory ? 'Close history' : 'History'}
          </button>
          <span className={`save-indicator save-${saveState}`}>
            {saveState === 'saved' && 'Saved'}
            {saveState === 'dirty' && 'Unsaved changes'}
            {saveState === 'saving' && 'Saving...'}
            {saveState === 'conflict' && (
              <>
                Changed elsewhere.
                <button className="theme-toggle" onClick={reloadLatest}>Load latest</button>
              </>
            )}
          </span>
        </div>
        {summary && (
          <div className="ai-summary">
            <span className="ai-summary-label">Summary</span>
            <p>{summary}</p>
            <button className="back-button" onClick={() => setSummary('')}>Dismiss</button>
          </div>
        )}
        <input
          className="editor-title"
          value={title}
          placeholder="Untitled"
          onChange={(e) => { setTitle(e.target.value); titleRef.current = e.target.value; setSaveState('dirty'); scheduleSave(); }}
        />
        <EditorContent editor={editor} className="editor-content" />
      </div>
      {showHistory && id && (
        <HistoryPanel documentId={id} onClose={() => setShowHistory(false)} onRestore={restoreText} />
      )}
      </div>
    </AppShell>
  );
}
