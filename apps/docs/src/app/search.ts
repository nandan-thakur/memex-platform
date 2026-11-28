import { apiFetchTo } from '@memex/auth-client';

const SEARCH_BASE = import.meta.env.VITE_MEMEX_SEARCH_URL ?? 'http://localhost:8082';

export interface SearchHit {
  documentId: string;
  title: string;
  /** Server-escaped HTML with <mark> around matches. */
  titleHighlight: string;
  /** Server-escaped HTML with <mark> around matches. */
  snippet: string;
  spaceName: string | null;
  ownerName: string;
  updatedAt: string;
  score: number;
}

export const searchApi = {
  search: (q: string, space?: string | null) =>
    apiFetchTo<SearchHit[]>(
      SEARCH_BASE,
      `/api/search?q=${encodeURIComponent(q)}${space ? `&space=${encodeURIComponent(space)}` : ''}`,
    ),
};
