import { Link, NavLink, useNavigate } from 'react-router-dom';
import { logout, useAuth } from '@memex/auth-client';
import { useTheme } from './theme';

export function TopBar() {
  const { user, setUser } = useAuth();
  const { theme, toggle } = useTheme();
  const navigate = useNavigate();

  return (
    <header className="app-topbar">
      <div className="topbar-left">
        <Link to="/" className="brand brand-link">Memex</Link>
        <nav className="topbar-nav" aria-label="Modules">
          <NavLink to="/" end>Docs</NavLink>
          {user?.role === 'ADMIN' && <NavLink to="/admin">Admin</NavLink>}
        </nav>
      </div>
      <div className="topbar-actions">
        <span className="user-chip">{user?.displayName} · {user?.role.toLowerCase()}</span>
        <button className="theme-toggle" onClick={toggle}>
          {theme === 'light' ? 'Dark' : 'Light'} mode
        </button>
        <button
          className="theme-toggle"
          onClick={() => logout().then(() => { setUser(null); navigate('/login'); })}
        >
          Sign out
        </button>
      </div>
    </header>
  );
}

export function Footer() {
  return (
    <footer className="app-footer">
      <span>Memex · micro-frontend shell</span>
    </footer>
  );
}
