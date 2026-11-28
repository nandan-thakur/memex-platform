import { apiFetchTo, apiSend } from '@memex/auth-client';

const USERS_BASE = import.meta.env.VITE_MEMEX_USERS_URL ?? 'http://localhost:8085';
const DASHBOARD_BASE = import.meta.env.VITE_MEMEX_ADMIN_URL ?? 'http://localhost:8084';

export type Role = 'ADMIN' | 'EDITOR' | 'VIEWER';

export interface ManagedUser {
  id: string;
  email: string;
  displayName: string;
  role: Role;
  disabled: boolean;
  createdAt: string;
  lastLoginAt: string | null;
}

export interface AuditEntry {
  id: number;
  actorEmail: string;
  action: string;
  targetEmail: string;
  detail: string | null;
  createdAt: string;
}

export interface DayCount { day: string; count: number }
export interface DayTypeCount { day: string; type: string; count: number }

export interface Overview {
  days: number;
  identity: {
    users: number;
    usersByRole: Record<Role, number>;
    disabledUsers: number;
    documents: number;
    spaces: number;
    signupsByDay: DayCount[];
    documentsByDay: DayCount[];
    topAuthors: { name: string; documents: number }[];
  };
  totalsByType: Record<string, number>;
  activity: DayTypeCount[];
  activeUsersByDay: DayCount[];
}

export const usersApi = {
  list: () => apiFetchTo<ManagedUser[]>(USERS_BASE, '/api/admin/users'),
  setRole: (id: string, role: Role) =>
    apiSend<ManagedUser>(USERS_BASE, `/api/admin/users/${id}/role`, 'PATCH', { role }),
  setDisabled: (id: string, disabled: boolean) =>
    apiSend<ManagedUser>(USERS_BASE, `/api/admin/users/${id}/disabled`, 'PATCH', { disabled }),
  audit: (limit = 50) => apiFetchTo<AuditEntry[]>(USERS_BASE, `/api/admin/audit?limit=${limit}`),
};

export const dashboardApi = {
  overview: (days = 30) => apiFetchTo<Overview>(DASHBOARD_BASE, `/api/admin/dashboard/overview?days=${days}`),
};
