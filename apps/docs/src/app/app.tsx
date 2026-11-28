import '../styles.css';
import { Navigate, Route, Routes } from 'react-router-dom';
import { CataloguePage } from './pages/CataloguePage';
import { EditorPage } from './pages/EditorPage';
import { SearchPage } from './pages/SearchPage';

/**
 * Docs remote. The shell mounts this at "/*" behind its auth gate, so these
 * routes keep the original URLs (/, /docs/:id, /search). No login, no chrome.
 */
export function DocsApp() {
  return (
    <Routes>
      <Route path="/" element={<CataloguePage />} />
      <Route path="/docs/:id" element={<EditorPage />} />
      <Route path="/search" element={<SearchPage />} />
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default DocsApp;
