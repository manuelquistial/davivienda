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

function statusLabel(status: DocumentStatus): string {
  switch (status) {
    case 'INDEXADO':
      return 'Disponible';
    case 'ERROR':
      return 'Error';
    default:
      return 'En proceso';
  }
}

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
  const [tab, setTab] = useState<Tab>('search');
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
          ? `“${event.title}” ya está listo para buscar y leer.`
          : `No se pudo procesar “${event.title}”. ${event.errorMessage ?? 'Revisa el archivo e inténtalo de nuevo.'}`,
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
      if (!file) throw new Error('Elige un archivo para continuar');
      const form = new FormData();
      form.append('file', file);
      form.append('title', title);
      form.append('author', author);
      form.append('category', category);
      form.append('tags', tags);
      return uploadDocument(form);
    },
    onSuccess: (data) => {
      setUploads((prev) => [data, ...prev]);
      setToast(`Recibimos “${data.title}”. Lo estamos preparando…`);
      setFile(null);
      setTitle('');
      setAuthor('');
      setCategory('');
      setTags('');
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

  const openDocument = (id: string) => {
    setSelectedId(id);
    setTab('viewer');
  };

  return (
    <div className="shell">
      <div className="atmosphere" aria-hidden="true" />

      <header className="topbar">
        <div className="brand-block">
          <p className="brand">DocSearch</p>
          <p className="brand-tag">Biblioteca técnica</p>
        </div>
        <nav className="nav" aria-label="Principal">
          <button
            type="button"
            className={tab === 'search' ? 'active' : ''}
            onClick={() => setTab('search')}
          >
            Buscar
          </button>
          <button
            type="button"
            className={tab === 'upload' ? 'active' : ''}
            onClick={() => setTab('upload')}
          >
            Subir
          </button>
          <button
            type="button"
            className={tab === 'viewer' ? 'active' : ''}
            onClick={() => setTab('viewer')}
          >
            Leer
          </button>
        </nav>
      </header>

      <section className="intro">
        <h1>Encuentra la guía correcta, sin perderte en carpetas.</h1>
        <p>
          Sube manuales y especificaciones, espéranos un momento mientras los
          preparamos, y busca por lo que recuerdas del contenido.
        </p>
      </section>

      {toast && (
        <div className="toast" onClick={() => setToast(null)} role="status">
          <span>{toast}</span>
          <span className="toast-dismiss">Cerrar</span>
        </div>
      )}

      <main className="main">
        {tab === 'upload' && (
          <section className="panel" aria-labelledby="upload-title">
            <div className="panel-head">
              <h2 id="upload-title">Subir documento</h2>
              <p>PDF, texto o Markdown. Completa los datos para que sea más fácil encontrarlo después.</p>
            </div>

            <form
              className="form"
              onSubmit={(e) => {
                e.preventDefault();
                uploadMutation.mutate();
              }}
            >
              <div className="form-grid">
                <label>
                  Título
                  <input
                    value={title}
                    onChange={(e) => setTitle(e.target.value)}
                    placeholder="Ej. Guía de APIs internas"
                    required
                  />
                </label>
                <label>
                  Autor
                  <input
                    value={author}
                    onChange={(e) => setAuthor(e.target.value)}
                    placeholder="Nombre o equipo"
                    required
                  />
                </label>
                <label className="span-2">
                  Categoría
                  <input
                    value={category}
                    onChange={(e) => setCategory(e.target.value)}
                    placeholder="Arquitectura, Operaciones…"
                    required
                  />
                </label>
                <label className="span-2">
                  Etiquetas
                  <input
                    value={tags}
                    onChange={(e) => setTags(e.target.value)}
                    placeholder="Separadas por coma: seguridad, pagos, onboarding"
                  />
                </label>
                <label className="span-2 file-field">
                  Archivo
                  <input
                    type="file"
                    accept=".txt,.pdf,.md,.markdown,text/plain,application/pdf,text/markdown"
                    onChange={(e) => setFile(e.target.files?.[0] ?? null)}
                    required
                  />
                  <span className="file-hint">
                    {file ? file.name : 'Arrastra o elige un archivo .pdf, .txt o .md'}
                  </span>
                </label>
              </div>
              <button type="submit" className="btn-primary" disabled={uploadMutation.isPending}>
                {uploadMutation.isPending ? 'Subiendo…' : 'Subir a la biblioteca'}
              </button>
            </form>

            <div className="recent">
              <h3>Actividad reciente</h3>
              {uploads.length === 0 ? (
                <p className="empty">Todavía no has subido nada en esta sesión.</p>
              ) : (
                <ul className="upload-list">
                  {uploads.map((item) => (
                    <li key={item.id}>
                      <div className="upload-meta">
                        <strong>{item.title}</strong>
                        <span>{new Date(item.createdAt).toLocaleString('es-CO')}</span>
                      </div>
                      <span className={statusClass(item.status)}>{statusLabel(item.status)}</span>
                      {item.status === 'INDEXADO' && (
                        <button type="button" className="btn-ghost" onClick={() => openDocument(item.id)}>
                          Abrir
                        </button>
                      )}
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </section>
        )}

        {tab === 'search' && (
          <section className="panel" aria-labelledby="search-title">
            <div className="panel-head">
              <h2 id="search-title">Buscar en la biblioteca</h2>
              <p>Escribe palabras o una frase. Revisamos títulos, datos del documento y el contenido.</p>
            </div>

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
                placeholder="¿Qué necesitas encontrar?"
                aria-label="Términos de búsqueda"
              />
              <button type="submit" className="btn-primary">
                Buscar
              </button>
            </form>

            {!submittedQuery && (
              <p className="empty">Prueba con un tema, un componente o una frase que recuerdes del documento.</p>
            )}
            {searchQuery.isFetching && <p className="empty">Buscando…</p>}
            {searchQuery.isError && (
              <p className="error">{(searchQuery.error as Error).message}</p>
            )}
            {searchQuery.data && searchQuery.data.total === 0 && (
              <p className="empty">No hay resultados para “{submittedQuery}”.</p>
            )}
            {searchQuery.data && searchQuery.data.total > 0 && (
              <>
                <p className="results-meta">
                  {searchQuery.data.total}{' '}
                  {searchQuery.data.total === 1 ? 'resultado' : 'resultados'}
                  <span>· página {page + 1} de {totalPages}</span>
                </p>
                <ul className="results">
                  {searchQuery.data.items.map((hit) => (
                    <li key={hit.id}>
                      <button type="button" className="result" onClick={() => openDocument(hit.id)}>
                        <div className="result-head">
                          <strong>{hit.title}</strong>
                          <span>
                            {hit.category}
                            {hit.version ? ` · v${hit.version}` : ''}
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
                    className="btn-ghost"
                    disabled={page <= 0}
                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                  >
                    Anterior
                  </button>
                  <button
                    type="button"
                    className="btn-ghost"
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
          <section className="panel" aria-labelledby="viewer-title">
            <div className="panel-head">
              <h2 id="viewer-title">Documento</h2>
              <p>Lee aquí el contenido preparado. Si lo necesitas, también puedes descargar el original.</p>
            </div>

            {!selectedId && (
              <p className="empty">
                Elige un resultado en Buscar, o abre un archivo disponible desde Subir.
              </p>
            )}
            {detailQuery.isFetching && <p className="empty">Cargando documento…</p>}
            {detailQuery.isError && (
              <p className="error">{(detailQuery.error as Error).message}</p>
            )}
            {detailQuery.data && (
              <article className="viewer">
                <header className="viewer-head">
                  <div>
                    <h3>{detailQuery.data.title}</h3>
                    <p className="viewer-file">{detailQuery.data.originalFilename}</p>
                  </div>
                  <span className={statusClass(detailQuery.data.status)}>
                    {statusLabel(detailQuery.data.status)}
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
                    <dd>{detailQuery.data.tags || 'Sin etiquetas'}</dd>
                  </div>
                </dl>
                <a className="btn-ghost download" href={fileUrl(detailQuery.data.id)}>
                  Descargar archivo original
                </a>
                <div className="body">
                  {detailQuery.data.status !== 'INDEXADO' ? (
                    <p className="empty">
                      {detailQuery.data.status === 'ERROR'
                        ? detailQuery.data.errorMessage || 'Este documento no se pudo preparar.'
                        : 'Aún estamos preparando el contenido. Vuelve en un momento.'}
                    </p>
                  ) : isMarkdown ? (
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
