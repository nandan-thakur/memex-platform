import { apiFetchTo } from '@memex/auth-client';

const VERSION_BASE = import.meta.env.VITE_MEMEX_VERSION_URL ?? 'http://localhost:8083';

export interface VersionSummary {
  versionNo: number;
  title: string;
  authorName: string;
  createdAt: string;
  snapshot: boolean;
  added: number;
  removed: number;
}

export interface VersionOp {
  t: '=' | '+' | '-';
  s: string;
}

export interface VersionDetail extends VersionSummary {
  contentText: string;
  opsVsPrevious: VersionOp[];
}

export const versionsApi = {
  /** Fire-and-forget after a successful save; a missed version must never break editing. */
  record: (documentId: string, title: string, contentText: string, authorName: string) =>
    apiFetchTo<VersionSummary>(VERSION_BASE, `/api/documents/${documentId}/versions`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title, contentText, authorName }),
    }),
  list: (documentId: string) =>
    apiFetchTo<VersionSummary[]>(VERSION_BASE, `/api/documents/${documentId}/versions`),
  detail: (documentId: string, versionNo: number) =>
    apiFetchTo<VersionDetail>(VERSION_BASE, `/api/documents/${documentId}/versions/${versionNo}`),
};
