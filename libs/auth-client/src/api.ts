/**
 * API client. The access token lives in memory only (never localStorage), so an
 * XSS payload cannot exfiltrate a long-lived credential. The refresh token is an
 * httpOnly cookie the browser sends automatically; /auth/refresh rotates it.
 */
const API_BASE = import.meta.env.VITE_MEMEX_API_URL ?? 'http://localhost:8081';

export interface MemexUser {
  id: string;
  email: string;
  displayName: string;
  role: 'ADMIN' | 'EDITOR' | 'VIEWER';
}

interface AuthResponse {
  accessToken: string;
  accessTokenExpiresAt: string;
  user: MemexUser;
}

let accessToken: string | null = null;

export function getAccessToken() {
  return accessToken;
}

async function post<T>(path: string, body?: unknown): Promise<T> {
  const res = await fetch(`${API_BASE}${path}`, {
    method: 'POST',
    headers: body ? { 'Content-Type': 'application/json' } : undefined,
    body: body ? JSON.stringify(body) : undefined,
    credentials: 'include',
  });
  if (!res.ok) {
    const message = res.status === 401 ? 'Invalid email or password' : `Request failed (${res.status})`;
    if (res.status === 403) throw new Error('This account is disabled. Contact an administrator.');
    throw new Error(res.status === 409 ? 'That email is already registered' : message);
  }
  return res.json() as Promise<T>;
}

export async function signup(email: string, displayName: string, password: string) {
  const data = await post<AuthResponse>('/auth/signup', { email, displayName, password });
  accessToken = data.accessToken;
  return data.user;
}

export async function login(email: string, password: string) {
  const data = await post<AuthResponse>('/auth/login', { email, password });
  accessToken = data.accessToken;
  return data.user;
}

/** Called once on app load: silently restores the session from the refresh cookie. */
export async function restoreSession(): Promise<MemexUser | null> {
  try {
    const data = await post<AuthResponse>('/auth/refresh');
    accessToken = data.accessToken;
    return data.user;
  } catch {
    return null;
  }
}

export async function logout() {
  await post('/auth/logout').catch(() => undefined);
  accessToken = null;
}

export async function apiFetch<T>(path: string, init?: RequestInit): Promise<T> {
  return apiFetchTo<T>(API_BASE, path, init);
}

/** Same as apiFetch but against another memex service (version-service, search-service). */
export async function apiFetchTo<T>(base: string, path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${base}${path}`, {
    ...init,
    headers: { ...(init?.headers ?? {}), Authorization: `Bearer ${accessToken}` },
    credentials: 'include',
  });
  if (!res.ok) throw new Error(`Request failed (${res.status})`);
  return res.json() as Promise<T>;
}

/** Authenticated JSON helper for write calls (POST/PUT/PATCH) against any memex service. */
export async function apiSend<T>(base: string, path: string, method: string, body?: unknown): Promise<T> {
  const res = await fetch(`${base}${path}`, {
    method,
    headers: {
      Authorization: `Bearer ${accessToken}`,
      ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
    },
    body: body === undefined ? undefined : JSON.stringify(body),
    credentials: 'include',
  });
  if (!res.ok) {
    let detail = '';
    try { detail = ((await res.json()) as { message?: string }).message ?? ''; } catch { /* no body */ }
    throw new Error(detail || `Request failed (${res.status})`);
  }
  return res.status === 204 ? (undefined as T) : (res.json() as Promise<T>);
}
