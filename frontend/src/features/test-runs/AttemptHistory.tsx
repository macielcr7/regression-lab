import { useCallback, useId, useState } from 'react'
import { Link } from 'react-router-dom'
import { getErrorMessage } from '../../shared/api'
import { Empty, ErrorNotice, Loading, Pagination } from '../../shared/components'
import { formatDate, isDefectUrl } from '../../shared/format'
import { useResource } from '../../shared/useResource'
import { importsApi, importUrl } from '../imports/importsApi'
import { ResultBadge } from './RunIndicators'
import { testRunsApi } from './testRunsApi'

export function AttemptHistory({ runId, itemId, count, initialExpanded = false }: { runId: string; itemId: string; count: number; initialExpanded?: boolean }) {
  const [expanded, setExpanded] = useState(initialExpanded)
  const panel = useId()
  return (
    <section className="attempt-history">
      <button type="button" className="button secondary" aria-expanded={expanded} aria-controls={panel}
        onClick={() => setExpanded(!expanded)}>Histórico de tentativas ({count})</button>
      <div id={panel} hidden={!expanded}>
        {expanded && <HistoryPage key={count} runId={runId} itemId={itemId} />}
      </div>
    </section>
  )
}

function HistoryPage({ runId, itemId }: { runId: string; itemId: string }) {
  const [page, setPage] = useState(0)
  const load = useCallback((signal: AbortSignal) => testRunsApi.attempts(runId, itemId, page, signal), [runId, itemId, page])
  const { state, retry } = useResource(load)
  if (state.status === 'loading') return <Loading />
  if (state.status === 'error') return <ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar as tentativas.')}</ErrorNotice>
  if (state.data.totalElements === 0) return <Empty title="Nenhuma tentativa registrada" />

  return (
    <>
      <ol className="attempt-list">
        {state.data.items.map((attempt) => (
          <li key={attempt.id}>
            <div className="section-heading">
              <strong>Tentativa {attempt.number}</strong>
              <ResultBadge status={attempt.status} />
            </div>
            <p className="muted">
              <time dateTime={attempt.recordedAt}>{formatDate(attempt.recordedAt)}</time>
              {attempt.origin === 'MIGRATED' && ' · Importada da v0.1.0'}
              {attempt.origin === 'IMPORTED' && ' · Automatizada'}
            </p>
            {attempt.note && <p className="preserve-text">{attempt.note}</p>}
            {attempt.defectUrl && <a href={attempt.defectUrl} target="_blank" rel="noopener noreferrer">Abrir referência de defeito</a>}
            {attempt.origin === 'IMPORTED' && attempt.importId && <div className="attempt-import-links">
              <Link to={importUrl(runId, attempt.importId)}>Ver importação</Link>
              <ImportBuildLink runId={runId} importId={attempt.importId} />
            </div>}
          </li>
        ))}
      </ol>
      <Pagination page={page} totalPages={state.data.totalPages} onChange={setPage} />
    </>
  )
}

function ImportBuildLink({ runId, importId }: { runId: string; importId: string }) {
  const load = useCallback((signal: AbortSignal) => importsApi.get(runId, importId, signal), [runId, importId])
  const { state, retry } = useResource(load)
  if (state.status === 'error') return <button type="button" className="text-button" onClick={retry}>Recarregar link do build</button>
  if (state.status !== 'ready' || !state.data.buildUrl || !isDefectUrl(state.data.buildUrl)) return null
  return <a href={state.data.buildUrl} target="_blank" rel="noopener noreferrer">Abrir build</a>
}
