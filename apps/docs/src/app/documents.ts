import { apiFetch } from '@memex/auth-client';

export interface MemexDocument {
  id: string;
  title: string;
  contentJson: string;
  contentText: string;
  spaceId: string | null;
  ownerName: string;
  ownerId: string;
  version: number;
  createdAt: string;
  updatedAt: string;
}

export interface Space {
  id: string;
  name: string;
  ownerName: string;
  createdAt: string;
}

export const documentsApi = {
  list: (spaceId?: string | null) =>
    apiFetch<MemexDocument[]>(`/api/documents${spaceId ? `?spaceId=${spaceId}` : ''}`),
  get: (id: string) => apiFetch<MemexDocument>(`/api/documents/${id}`),
  create: (title: string, spaceId: string | null) =>
    apiFetch<MemexDocument>('/api/documents', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title, contentJson: '{"type":"doc","content":[]}', contentText: '', spaceId }),
    }),
  update: (doc: MemexDocument, title: string, contentJson: string, contentText: string) =>
    apiFetch<MemexDocument>(`/api/documents/${doc.id}`, {
      method: 'PUT',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ version: doc.version, title, contentJson, contentText, spaceId: doc.spaceId }),
    }),
  remove: (id: string) => apiFetch<void>(`/api/documents/${id}`, { method: 'DELETE' }),
};

export const spacesApi = {
  list: () => apiFetch<Space[]>('/api/spaces'),
  create: (name: string) =>
    apiFetch<Space>('/api/spaces', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ name }),
    }),
};
