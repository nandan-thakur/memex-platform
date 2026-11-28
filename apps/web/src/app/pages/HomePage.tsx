import { logout } from '../api';
import { useAuth } from '../auth';
import { useTheme } from '../theme';

export function HomePage() {
  const { user, setUser } = useAuth();
  const { theme, toggle } = useTheme();

  return (
    <>
      <header className="app-topbar">
        <span className="brand">Memex</span>
        <div className="topbar-actions">
          <span className="user-chip">{user?.displayName} · {user?.role.toLowerCase()}</span>
          <button className="theme-toggle" onClick={toggle}>
            {theme === 'light' ? 'Dark' : 'Light'} mode
          </button>
          <button className="theme-toggle" onClick={() => logout().then(() => setUser(null))}>
            Sign out
          </button>
        </div>
      </header>
      <main className="home-empty">
        <h2>Your knowledge hub is taking shape</h2>
        <p>
          The document editor, catalogue and search arrive in the next phases.
          Signed in as {user?.email}.
        </p>
      </main>
    </>
  );
}
