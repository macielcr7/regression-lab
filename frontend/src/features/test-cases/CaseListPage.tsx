import { ChevronRight, Plus } from 'lucide-react'
import { useCallback } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { getErrorMessage } from '../../shared/api'
import { Empty, ErrorNotice, Loading, PageHeading, Pagination } from '../../shared/components'
import { formatDate } from '../../shared/format'
import { useListParams } from '../../shared/useListParams'
import { useResource } from '../../shared/useResource'
import { testCasesApi } from './testCasesApi'

const filters = ['ACTIVE', 'ARCHIVED'] as const
const labels = { ACTIVE: 'Ativos', ARCHIVED: 'Arquivados' }

export function CaseListPage() {
  const { status, page, setStatus, setPage } = useListParams('ACTIVE', filters)
  const { search } = useLocation()
  const load = useCallback((signal: AbortSignal) => testCasesApi.list(status, page, signal), [status, page])
  const { state, retry } = useResource(load)

  return (
    <>
      <PageHeading title="Casos de teste" description="Mantenha os passos e resultados esperados para suas rodadas."
        action={<Link to="/test-cases/new" className="button primary"><Plus size={18} aria-hidden="true" />Novo caso</Link>} />
      <div className="filters" role="group" aria-label="Estado do caso">
        {filters.map((filter) => (
          <button key={filter} type="button" aria-pressed={status === filter} onClick={() => setStatus(filter)}>
            {labels[filter]}
          </button>
        ))}
      </div>
      {state.status === 'loading' && <Loading />}
      {state.status === 'error' && <ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar os casos.')}</ErrorNotice>}
      {state.status === 'ready' && (
        <section className="panel record-panel" aria-label="Lista de casos">
          {state.data.items.length ? (
            <>
              <div className="case-row list-labels" aria-hidden="true"><span>Título</span><span>Passos</span><span>Atualização</span><span /></div>
              <ul className="records">
                {state.data.items.map((testCase) => (
                  <li key={testCase.id}>
                    <Link className="case-row record-link" to={'/test-cases/' + testCase.id + '/edit'} state={{ backTo: '/test-cases' + search }}>
                      <strong>{testCase.title}</strong>
                      <span className="muted">{testCase.steps.length} {testCase.steps.length === 1 ? 'passo' : 'passos'}</span>
                      <time className="muted date" dateTime={testCase.updatedAt}>{formatDate(testCase.updatedAt)}</time>
                      <ChevronRight size={18} className="row-arrow" aria-hidden="true" />
                    </Link>
                  </li>
                ))}
              </ul>
            </>
          ) : <Empty title={status === 'ACTIVE' ? 'Nenhum caso ativo neste filtro' : 'Nenhum caso arquivado neste filtro'} />}
          <Pagination page={state.data.page} totalPages={state.data.totalPages} onChange={setPage} />
        </section>
      )}
    </>
  )
}
