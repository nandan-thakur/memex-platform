import '../styles.css';
import { NavLink, Navigate, Route, Routes } from 'react-router-dom';
import { AuditPage } from './pages/AuditPage';
import { DashboardPage } from './pages/DashboardPage';
import { UsersPage } from './pages/UsersPage';

/**
 * Admin remote. The shell mounts this at /admin/* behind its ADMIN gate; the
 * backend services re-check the role on every call, so the gate is UX only.
 * Routes are relative to the shell mount point (/admin).
 */
export function AdminApp() {
  return (
    <div className="admin">
      <nav className="admin-nav" aria-label="Admin sections">
        <NavLink to="/admin" end>Dashboard</NavLink>
        <NavLink to="/admin/users">Users</NavLink>
        <NavLink to="/admin/audit">Audit log</NavLink>
      </nav>
      <section className="admin-body">
        <Routes>
          <Route index element={<DashboardPage />} />
          <Route path="users" element={<UsersPage />} />
          <Route path="audit" element={<AuditPage />} />
          <Route path="*" element={<Navigate to="/admin" replace />} />
        </Routes>
      </section>
    </div>
  );
}

export default AdminApp;
