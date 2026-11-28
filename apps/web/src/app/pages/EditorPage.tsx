import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { EditorContent, useEditor } from '@tiptap/react';
import StarterKit from '@tiptap/starter-kit';
import { documentsApi, type MemexDocument } from '../documents';
import { AppShell } from '../AppShell';

type SaveState = 'saved' | 'dirty' | 'saving' | 'conflict';

const AUTOSAVE_DELAY_MS = 1200;

export function EditorPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [doc, setDoc] = useState<MemexDocument | null>(null);
  const [title, setTitle] = useState('');
  const [saveState, setSaveState] = useState<SaveState>('saved');
  const [notFound, setNotFound] = useState(false);
  const saveTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  // The version we last confirmed on the server. Guards the autosave against
  // silently writing over a newer copy (the server enforces it with 409 too).
  const versionRef = useRef(0);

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
        { ...snapshot, title } as MemexDocument,
        title,
        JSON.stringify(editor.getJSON()),
        editor.getText(),
      );
      versionRef.current = updated.version;
      setDoc(updated);
      setSaveState('saved');
    } catch (e) {
      if (e instanceof Error && e.message.includes('409')) {
        setSaveState('conflict');
      } else {
        setSaveState('dirty');
      }
    }
  }, [editor, id, title, doc?.spaceId]);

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
    versionRef.current = fresh.version;
    editor.commands.setContent(JSON.parse(fresh.contentJson));
    setSaveState('saved');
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
      <div className="editor-page">
        <div className="editor-toolbar">
          <button className="back-button" onClick={() => navigate('/')}>← Catalogue</button>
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
        <input
          className="editor-title"
          value={title}
          placeholder="Untitled"
          onChange={(e) => { setTitle(e.target.value); setSaveState('dirty'); scheduleSave(); }}
        />
        <EditorContent editor={editor} className="editor-content" />
      </div>
    </AppShell>
  );
}
