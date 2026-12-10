import { ChevronRight, Plus } from 'lucide-react'
import { useCallback } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { getErrorMessage } from '../../shared/api'
import { Empty, ErrorNotice, Loading, PageHeading, Pagination } from '../../shared/components'
import { formatDate } from '../../shared/format'
import { useListParams } from '../../shared/useListParams'
import { useResource } from '../../shared/useResource'
import { RunBadge, RunProgress } from './RunIndicators'
import { testRunsApi } from './testRunsApi'

const filters = ['ALL', 'OPEN', 'CLOSED'] as const
const labels = { ALL: 'Todas', OPEN: 'Abertas', CLOSED: 'Encerradas' }

export function RunListPage() {
  const { status, page, setStatus, setPage } = useListParams('ALL', filters)
  const { search } = useLocation()
  const load = useCallback((signal: AbortSignal) => testRunsApi.list(status === 'ALL' ? undefined : status, page, signal),
    [status, page])
  const { state, retry } = useResource(load)

  return (
    <>
      <PageHeading title="Rodadas de teste" description="Acompanhe a regressão de cada versão."
        action={<Link to="/runs/new" className="button primary"><Plus size={18} aria-hidden="true" />Nova rodada</Link>} />
      <div className="filters" role="group" aria-label="Estado da rodada">
        {filters.map((filter) => (
          <button key={filter} type="button" aria-pressed={status === filter} onClick={() => setStatus(filter)}>
            {labels[filter]}
          </button>
        ))}
      </div>
      {state.status === 'loading' && <Loading />}
      {state.status === 'error' && <ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar as rodadas.')}</ErrorNotice>}
      {state.status === 'ready' && (
        <section className="panel record-panel" aria-label="Lista de rodadas">
          {state.data.items.length === 0 ? (
            <Empty title={status === 'ALL' ? 'Nenhuma rodada por aqui' : 'Nenhuma rodada neste filtro'}>
              {status === 'ALL' && <p className="muted">Abra uma rodada para selecionar os casos da sua regressão.</p>}
            </Empty>
          ) : (
            <>
              <div className="run-row list-labels" aria-hidden="true"><span>Versão</span><span>Estado</span><span>Progresso</span><span>Abertura</span><span /></div>
              <ul className="records">
                {state.data.items.map((run) => (
                  <li key={run.id}>
                    <Link className="run-row record-link" to={'/runs/' + run.id} state={{ backTo: '/runs' + search }}>
                      <strong>{run.version}</strong>
                      <RunBadge status={run.status} />
                      <RunProgress summary={run.summary} />
                      <time className="muted date" dateTime={run.openedAt}>{formatDate(run.openedAt)}</time>
                      <ChevronRight size={18} className="row-arrow" aria-hidden="true" />
                    </Link>
                  </li>
                ))}
              </ul>
            </>
          )}
          <Pagination page={state.data.page} totalPages={state.data.totalPages} onChange={setPage} />
        </section>
      )}
    </>
  )
}
