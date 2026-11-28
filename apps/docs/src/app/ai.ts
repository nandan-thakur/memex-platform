import { apiFetchTo, getAccessToken } from '@memex/auth-client';

const AI_BASE = import.meta.env.VITE_MEMEX_AI_URL ?? 'http://localhost:8090';

export interface AiSource {
  n: number;
  documentId: string;
  title: string;
  snippet: string;
}

export interface HybridHit {
  documentId: string;
  title: string;
  snippetHtml: string;
  foundBy: ('bm25' | 'semantic')[];
  score: number;
}

export const aiApi = {
  hybrid: (q: string) =>
    apiFetchTo<{ results: HybridHit[] }>(AI_BASE, `/api/search/hybrid?q=${encodeURIComponent(q)}`),
  summarizeDocument: (documentId: string) =>
    apiFetchTo<{ summary: string; provider: string; title: string }>(
      AI_BASE, `/api/ai/documents/${documentId}/summary`, { method: 'POST' }),
  summarizeVersions: (documentId: string, fromVersion: number, toVersion: number) =>
    apiFetchTo<{ summary: string; provider: string }>(AI_BASE, '/api/ai/versions/summary', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ documentId, fromVersion, toVersion }),
    }),
};

/** Streams the RAG answer over SSE: sources first, then tokens, then done. */
export async function askStream(
  question: string,
  handlers: {
    onSources: (sources: AiSource[]) => void;
    onToken: (token: string) => void;
    onDone: (provider: string) => void;
    onError: (message: string) => void;
  },
) {
  try {
    const res = await fetch(`${AI_BASE}/api/ai/ask`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${getAccessToken()}`,
      },
      body: JSON.stringify({ question }),
    });
    if (!res.ok || !res.body) {
      handlers.onError(`Ask failed (${res.status})`);
      return;
    }
    const reader = res.body.getReader();
    const decoder = new TextDecoder();
    let buffer = '';
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const events = buffer.split('\n\n');
      buffer = events.pop() ?? '';
      for (const raw of events) {
        const eventLine = raw.match(/^event: (.+)$/m)?.[1];
        const dataLine = raw.match(/^data: (.*)$/m)?.[1];
        if (!eventLine || !dataLine) continue;
        const data = JSON.parse(dataLine);
        if (eventLine === 'sources') handlers.onSources(data);
        if (eventLine === 'token') handlers.onToken(data);
        if (eventLine === 'done') handlers.onDone(data.provider);
      }
    }
  } catch {
    handlers.onError('AI service unavailable');
  }
}
