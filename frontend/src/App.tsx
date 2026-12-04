import { useCallback, useMemo, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import ReactMarkdown from 'react-markdown';
import {
  fileUrl,
  getDocument,
  searchDocuments,
  uploadDocument,
  type DocumentStatus,
  type StatusEvent,
  type UploadResponse,
} from './api';
import { useDocumentEvents } from './hooks/useDocumentEvents';
import './App.css';

type Tab = 'upload' | 'search' | 'viewer';

function statusClass(status: DocumentStatus): string {
  switch (status) {
    case 'INDEXADO':
      return 'badge ok';
    case 'ERROR':
      return 'badge err';
    default:
      return 'badge pending';
  }
}

export default function App() {
  const queryClient = useQueryClient();
  const [tab, setTab] = useState<Tab>('upload');
  const [uploads, setUploads] = useState<UploadResponse[]>([]);
  const [toast, setToast] = useState<string | null>(null);
  const [query, setQuery] = useState('');
  const [submittedQuery, setSubmittedQuery] = useState('');
  const [page, setPage] = useState(0);
  const pageSize = 5;
  const [selectedId, setSelectedId] = useState<string | null>(null);

  const [title, setTitle] = useState('');
  const [author, setAuthor] = useState('');
  const [category, setCategory] = useState('');
  const [tags, setTags] = useState('');
  const [version, setVersion] = useState('1.0');
  const [file, setFile] = useState<File | null>(null);

  const onEvent = useCallback(
    (event: StatusEvent) => {
      setUploads((prev) =>
        prev.map((item) =>
          item.id === event.documentId
            ? { ...item, status: event.status }
            : item,
        ),
      );
      setToast(
        event.status === 'INDEXADO'
          ? `«${event.title}» indexado`
          : `«${event.title}» falló: ${event.errorMessage ?? 'error'}`,
      );
      queryClient.invalidateQueries({ queryKey: ['search'] });
      if (selectedId === event.documentId) {
        queryClient.invalidateQueries({ queryKey: ['document', selectedId] });
      }
    },
    [queryClient, selectedId],
  );

  useDocumentEvents(onEvent);

  const uploadMutation = useMutation({
    mutationFn: async () => {
      if (!file) throw new Error('Selecciona un archivo');
      const form = new FormData();
      form.append('file', file);
      form.append('title', title);
      form.append('author', author);
      form.append('category', category);
      form.append('tags', tags);
      form.append('version', version);
      return uploadDocument(form);
    },
    onSuccess: (data) => {
      setUploads((prev) => [data, ...prev]);
      setToast(`Carga aceptada: ${data.id}`);
      setFile(null);
    },
    onError: (err: Error) => setToast(err.message),
  });

  const searchQuery = useQuery({
    queryKey: ['search', submittedQuery, page, pageSize],
    queryFn: () => searchDocuments(submittedQuery, page, pageSize),
    enabled: submittedQuery.trim().length > 0,
  });

  const totalPages = searchQuery.data
    ? Math.max(1, Math.ceil(searchQuery.data.total / searchQuery.data.pageSize))
    : 1;

  const detailQuery = useQuery({
    queryKey: ['document', selectedId],
    queryFn: () => getDocument(selectedId!),
    enabled: !!selectedId,
  });

  const isMarkdown = useMemo(() => {
    const name = detailQuery.data?.originalFilename?.toLowerCase() ?? '';
    return name.endsWith('.md') || name.endsWith('.markdown');
  }, [detailQuery.data]);

  return (
    <div className="app">
      <header className="hero">
        <p className="eyebrow">DocSearch</p>
        <h1>Buscador y visor de documentos técnicos</h1>
        <p className="subtitle">
          Carga asíncrona, full-text con PostgreSQL (sin LIKE) y notificaciones SSE.
        </p>
        <nav className="tabs">
          <button className={tab === 'upload' ? 'active' : ''} onClick={() => setTab('upload')}>
            Cargar
          </button>
          <button className={tab === 'search' ? 'active' : ''} onClick={() => setTab('search')}>
            Buscar
          </button>
          <button className={tab === 'viewer' ? 'active' : ''} onClick={() => setTab('viewer')}>
            Visor
          </button>
        </nav>
      </header>

      {toast && (
        <div className="toast" onClick={() => setToast(null)} role="status">
          {toast}
        </div>
      )}

      <main>
        {tab === 'upload' && (
          <section className="panel">
            <h2>Carga de documento</h2>
            <form
              className="form"
              onSubmit={(e) => {
                e.preventDefault();
                uploadMutation.mutate();
              }}
            >
              <label>
                Título
                <input value={title} onChange={(e) => setTitle(e.target.value)} required />
              </label>
              <label>
                Autor
                <input value={author} onChange={(e) => setAuthor(e.target.value)} required />
              </label>
              <label>
                Categoría
                <input value={category} onChange={(e) => setCategory(e.target.value)} required />
              </label>
              <label>
                Etiquetas
                <input
                  value={tags}
                  onChange={(e) => setTags(e.target.value)}
                  placeholder="spring, fts, arquitectura"
                />
              </label>
              <label>
                Versión
                <input value={version} onChange={(e) => setVersion(e.target.value)} required />
              </label>
              <label>
                Archivo (TXT, PDF, Markdown)
                <input
                  type="file"
                  accept=".txt,.pdf,.md,.markdown,text/plain,application/pdf,text/markdown"
                  onChange={(e) => setFile(e.target.files?.[0] ?? null)}
                  required
                />
              </label>
              <button type="submit" disabled={uploadMutation.isPending}>
                {uploadMutation.isPending ? 'Subiendo…' : 'Subir documento'}
              </button>
            </form>

            <h3>Seguimiento en tiempo real</h3>
            {uploads.length === 0 ? (
              <p className="muted">Aún no hay cargas en esta sesión.</p>
            ) : (
              <ul className="upload-list">
                {uploads.map((item) => (
                  <li key={item.id}>
                    <div>
                      <strong>{item.title}</strong>
                      <span className="muted">{item.id}</span>
                    </div>
                    <span className={statusClass(item.status)}>{item.status}</span>
                    {item.status === 'INDEXADO' && (
                      <button
                        type="button"
                        className="linkish"
                        onClick={() => {
                          setSelectedId(item.id);
                          setTab('viewer');
                        }}
                      >
                        Ver
                      </button>
                    )}
                  </li>
                ))}
              </ul>
            )}
          </section>
        )}

        {tab === 'search' && (
          <section className="panel">
            <h2>Búsqueda full-text</h2>
            <form
              className="search-bar"
              onSubmit={(e) => {
                e.preventDefault();
                setPage(0);
                setSubmittedQuery(query.trim());
              }}
            >
              <input
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Ej: arquitectura hexagonal, indexación, tsvector…"
              />
              <button type="submit">Buscar</button>
            </form>

            {searchQuery.isFetching && <p className="muted">Buscando…</p>}
            {searchQuery.isError && (
              <p className="error">{(searchQuery.error as Error).message}</p>
            )}
            {searchQuery.data && (
              <>
                <p className="muted">
                  {searchQuery.data.total} resultado(s) · página {page + 1}/{totalPages} ·{' '}
                  {searchQuery.data.tookMs} ms
                </p>
                <ul className="results">
                  {searchQuery.data.items.map((hit) => (
                    <li key={hit.id}>
                      <button
                        type="button"
                        className="result"
                        onClick={() => {
                          setSelectedId(hit.id);
                          setTab('viewer');
                        }}
                      >
                        <div className="result-head">
                          <strong>{hit.title}</strong>
                          <span className="muted">
                            {hit.category} · v{hit.version} · rank {hit.rank.toFixed(3)}
                          </span>
                        </div>
                        <p
                          className="highlight"
                          dangerouslySetInnerHTML={{ __html: hit.highlight }}
                        />
                      </button>
                    </li>
                  ))}
                </ul>
                <div className="pager">
                  <button
                    type="button"
                    disabled={page <= 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    Anterior
                  </button>
                  <button
                    type="button"
                    disabled={page + 1 >= totalPages}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    Siguiente
                  </button>
                </div>
              </>
            )}
          </section>
        )}

        {tab === 'viewer' && (
          <section className="panel">
            <h2>Visor</h2>
            {!selectedId && <p className="muted">Selecciona un documento desde búsqueda o cargas.</p>}
            {detailQuery.isFetching && <p className="muted">Cargando…</p>}
            {detailQuery.isError && (
              <p className="error">{(detailQuery.error as Error).message}</p>
            )}
            {detailQuery.data && (
              <article className="viewer">
                <header>
                  <h3>{detailQuery.data.title}</h3>
                  <span className={statusClass(detailQuery.data.status)}>
                    {detailQuery.data.status}
                  </span>
                </header>
                <dl className="meta">
                  <div>
                    <dt>Autor</dt>
                    <dd>{detailQuery.data.author}</dd>
                  </div>
                  <div>
                    <dt>Categoría</dt>
                    <dd>{detailQuery.data.category}</dd>
                  </div>
                  <div>
                    <dt>Versión</dt>
                    <dd>{detailQuery.data.version}</dd>
                  </div>
                  <div>
                    <dt>Etiquetas</dt>
                    <dd>{detailQuery.data.tags || '—'}</dd>
                  </div>
                </dl>
                <a className="download" href={fileUrl(detailQuery.data.id)}>
                  Descargar original
                </a>
                <div className="body">
                  {isMarkdown ? (
                    <ReactMarkdown>{detailQuery.data.contentText ?? ''}</ReactMarkdown>
                  ) : (
                    <pre>{detailQuery.data.contentText}</pre>
                  )}
                </div>
              </article>
            )}
          </section>
        )}
      </main>
    </div>
  );
}
