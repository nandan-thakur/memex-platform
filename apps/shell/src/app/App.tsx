import { lazy } from 'react';
import { Navigate, Outlet, Route, Routes } from 'react-router-dom';
import { useAuth } from '@memex/auth-client';
import { LoginPage } from './LoginPage';
import { SignupPage } from './SignupPage';
import { Footer, TopBar } from './TopBar';
import { RemoteBoundary } from './RemoteBoundary';

// Remotes are loaded at runtime via Module Federation (see vite.config.mts).
const DocsApp = lazy(() => import('docs/App'));
const AdminApp = lazy(() => import('admin/App'));

/** Auth gate: everything below needs a session. */
function RequireAuth() {
  const { user, loading } = useAuth();
  if (loading) return null;
  return user ? <Outlet /> : <Navigate to="/login" replace />;
}

function RequireAdmin() {
  const { user } = useAuth();
  if (user?.role !== 'ADMIN') {
    return (
      <div className="remote-error" role="alert">
        <h2>Admins only</h2>
        <p className="muted">Your account does not have access to the admin panel.</p>
      </div>
    );
  }
  return <Outlet />;
}

function Layout() {
  return (
    <div className="app-shell">
      <TopBar />
      <main className="shell-main"><Outlet /></main>
      <Footer />
    </div>
  );
}

export function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/signup" element={<SignupPage />} />
      <Route element={<RequireAuth />}>
        <Route element={<Layout />}>
          <Route element={<RequireAdmin />}>
            <Route path="/admin/*" element={<RemoteBoundary name="admin"><AdminApp /></RemoteBoundary>} />
          </Route>
          <Route path="/*" element={<RemoteBoundary name="docs"><DocsApp /></RemoteBoundary>} />
        </Route>
      </Route>
    </Routes>
  );
}

export default App;
