import { usePermission } from '../session/access'
import { DecisionLabel } from '../quality-gates/GatePanel'
import { ChevronRight, Layers3, Plus } from 'lucide-react'
import { useCallback } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { getErrorMessage } from '../../shared/api'
import type { Page } from '../../shared/api'
import { Empty, ErrorNotice, Loading, PageHeading, Pagination, SearchField } from '../../shared/components'
import { formatDate } from '../../shared/format'
import { useDebouncedSearch } from '../../shared/useDebouncedSearch'
import { useListParams } from '../../shared/useListParams'
import { useResource } from '../../shared/useResource'
import { RunInsights } from './RunInsights'
import { RunBadge, RunProgress, ResultCounts } from './RunIndicators'
import { testRunsApi } from './testRunsApi'
import type { RunOverview } from './testRunsApi'

const filters = ['ALL', 'OPEN', 'CLOSED'] as const
const labels = { ALL: 'Todas', OPEN: 'Abertas', CLOSED: 'Encerradas' }

const loadRecent = (signal: AbortSignal) => testRunsApi.list(undefined, 0, signal)

export function RunListPage() {
  const write = usePermission('EXECUTE_RUN')
  const { status, page, setStatus, setPage, searchText, setSearchText } = useListParams('ALL', filters)
  const query = useDebouncedSearch(searchText)
  const { state, retry } = useResource(loadRecent)
  const filtered = status !== 'ALL' || page !== 0 || !!query

  return (
    <>
      <PageHeading title="Rodadas de teste"
        action={write && <Link to="/runs/new" className="button primary"><Plus size={18} aria-hidden="true" />Nova rodada</Link>} />
      {state.status === 'loading' && <div className="insights-placeholder" aria-busy="true" />}
      {state.status === 'ready' && <RunInsights recent={state.data.items} />}
      {state.status === 'error' && <ErrorNotice retry={retry}>
        {getErrorMessage(state.error, 'Não foi possível carregar as rodadas recentes.')}
      </ErrorNotice>}
      <div className="list-toolbar">
        <div className="filters" role="group" aria-label="Estado da rodada">
          {filters.map((filter) => (
            <button key={filter} type="button" aria-pressed={status === filter} onClick={() => setStatus(filter)}>
              {labels[filter]}
            </button>
          ))}
        </div>
        <SearchField label="Buscar por versão" value={searchText} onChange={setSearchText} />
      </div>
      {filtered
        ? <FilteredRuns status={status} query={query} page={page} onPage={setPage} onClear={() => setSearchText('')} />
        : state.status === 'ready' && <RunRecords data={state.data} onPage={setPage} />}
    </>
  )
}

function FilteredRuns({ status, query, page, onPage, onClear }: {
  status: typeof filters[number]
  query: string
  page: number
  onPage: (page: number) => void
  onClear: () => void
}) {
  const load = useCallback((signal: AbortSignal) => testRunsApi.list(status === 'ALL' ? undefined : status, page, signal, query),
    [status, page, query])
  const { state, retry } = useResource(load)
  if (state.status === 'loading') return <Loading />
  if (state.status === 'error') return <ErrorNotice retry={retry}>
    {getErrorMessage(state.error, 'Não foi possível carregar as rodadas.')}
  </ErrorNotice>
  return <RunRecords data={state.data} onPage={onPage} onClear={query ? onClear : undefined} />
}

function RunRecords({ data, onPage, onClear }: {
  data: Page<RunOverview>
  onPage: (page: number) => void
  onClear?: () => void
}) {
  const { search } = useLocation()
  return (
    <section className="panel record-panel" aria-label="Lista de rodadas">
      {data.items.length === 0 ? (
        <Empty title={onClear ? 'Nenhuma versão encontrada' : 'Nenhuma rodada nesta página'}>
          {onClear ? <button className="text-button" type="button" onClick={onClear}>Ver todas as versões</button> :
            data.page === 0 && !search && <p className="muted">Selecione Nova rodada para começar sua primeira execução.</p>}
        </Empty>
      ) : (
        <>
          <div className="run-row list-labels" aria-hidden="true">
            <span>Versão</span><span>Estado e parecer</span><span>Progresso</span><span>Resultados</span><span>Abertura</span><span />
          </div>
          <ul className="records">
            {data.items.map((run) => (
              <li key={run.id}>
                <Link className="run-row record-link" to={'/runs/' + run.id} state={{ backTo: '/runs' + search }}>
                  <span className="record-title">
                    <span className="record-icon"><Layers3 size={16} aria-hidden="true" /></span>
                    <strong>{run.version}</strong>
                  </span>
                  <span className="run-decision"><RunBadge status={run.status} />
                    <DecisionLabel decision={run.qualityGateDecision} /></span>
                  <RunProgress summary={run.summary} />
                  <ResultCounts summary={run.summary} />
                  <time className="muted date" dateTime={run.openedAt}>{formatDate(run.openedAt)}</time>
                  <ChevronRight size={18} className="row-arrow" aria-hidden="true" />
                </Link>
              </li>
            ))}
          </ul>
        </>
      )}
      <Pagination page={data.page} totalPages={data.totalPages} onChange={onPage} />
    </section>
  )
}
