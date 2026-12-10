import { useCallback, useId, useState } from 'react'
import { getErrorMessage } from '../../shared/api'
import { Empty, ErrorNotice, Loading, Pagination } from '../../shared/components'
import { formatDate } from '../../shared/format'
import { useResource } from '../../shared/useResource'
import { ResultBadge } from './RunIndicators'
import { testRunsApi } from './testRunsApi'

export function AttemptHistory({ runId, itemId, count }: { runId: string; itemId: string; count: number }) {
  const [expanded, setExpanded] = useState(false)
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
            </p>
            {attempt.note && <p className="preserve-text">{attempt.note}</p>}
            {attempt.defectUrl && <a href={attempt.defectUrl} target="_blank" rel="noopener noreferrer">Abrir referência de defeito</a>}
          </li>
        ))}
      </ol>
      <Pagination page={page} totalPages={state.data.totalPages} onChange={setPage} />
    </>
  )
}
