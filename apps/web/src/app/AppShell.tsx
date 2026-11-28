import { Link, useNavigate } from 'react-router-dom';
import { logout } from './api';
import { useAuth } from './auth';
import { useTheme } from './theme';
import type { ReactNode } from 'react';

export function AppShell({ children }: { children: ReactNode }) {
  const { user, setUser } = useAuth();
  const { theme, toggle } = useTheme();
  const navigate = useNavigate();

  return (
    <div className="app-shell">
      <header className="app-topbar">
        <Link to="/" className="brand brand-link">Memex</Link>
        <div className="topbar-actions">
          <span className="user-chip">{user?.displayName} · {user?.role.toLowerCase()}</span>
          <button className="theme-toggle" onClick={toggle}>
            {theme === 'light' ? 'Dark' : 'Light'} mode
          </button>
          <button className="theme-toggle" onClick={() => logout().then(() => { setUser(null); navigate('/login'); })}>
            Sign out
          </button>
        </div>
      </header>
      {children}
    </div>
  );
}
