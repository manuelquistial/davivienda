const API_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8088';

export type DocumentStatus = 'PROCESANDO' | 'INDEXADO' | 'ERROR';

export interface UploadResponse {
  id: string;
  status: DocumentStatus;
  title: string;
  createdAt: string;
}

export interface SearchHit {
  id: string;
  title: string;
  author: string;
  category: string;
  tags: string;
  version: string;
  highlight: string;
  rank: number;
}

export interface SearchResponse {
  items: SearchHit[];
  total: number;
  page: number;
  pageSize: number;
  tookMs: number;
}

export interface DocumentDetail {
  id: string;
  title: string;
  author: string;
  category: string;
  tags: string;
  version: string;
  originalFilename: string;
  contentType: string;
  status: DocumentStatus;
  errorMessage: string | null;
  contentText: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface StatusEvent {
  documentId: string;
  status: DocumentStatus;
  title: string;
  errorMessage: string | null;
  occurredAt: string;
}

export async function uploadDocument(form: FormData): Promise<UploadResponse> {
  const res = await fetch(`${API_URL}/api/documents`, {
    method: 'POST',
    body: form,
  });
  if (!res.ok) {
    throw new Error(await readError(res));
  }
  return res.json();
}

export async function searchDocuments(
  q: string,
  page = 0,
  pageSize = 10,
): Promise<SearchResponse> {
  const params = new URLSearchParams({
    q,
    page: String(page),
    pageSize: String(pageSize),
  });
  const res = await fetch(`${API_URL}/api/documents/search?${params}`);
  if (!res.ok) {
    throw new Error(await readError(res));
  }
  return res.json();
}

export async function getDocument(id: string): Promise<DocumentDetail> {
  const res = await fetch(`${API_URL}/api/documents/${id}`);
  if (!res.ok) {
    throw new Error(await readError(res));
  }
  return res.json();
}

export function eventsUrl(): string {
  return `${API_URL}/api/documents/events`;
}

export function fileUrl(id: string): string {
  return `${API_URL}/api/documents/${id}/file`;
}

async function readError(res: Response): Promise<string> {
  try {
    const body = await res.json();
    return body.message ?? res.statusText;
  } catch {
    return res.statusText;
  }
}
