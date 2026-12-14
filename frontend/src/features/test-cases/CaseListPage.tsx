import { usePermission } from '../session/access'
import { ChevronRight, FileCheck2, Plus } from 'lucide-react'
import { useCallback } from 'react'
import { Link, useLocation } from 'react-router-dom'
import { getErrorMessage } from '../../shared/api'
import { Empty, ErrorNotice, Loading, PageHeading, Pagination, SearchField } from '../../shared/components'
import { formatDate } from '../../shared/format'
import { useDebouncedSearch } from '../../shared/useDebouncedSearch'
import { useListParams } from '../../shared/useListParams'
import { useResource } from '../../shared/useResource'
import { testCasesApi } from './testCasesApi'

const filters = ['ACTIVE', 'ARCHIVED'] as const
const labels = { ACTIVE: 'Ativos', ARCHIVED: 'Arquivados' }

export function CaseListPage() {
  const write = usePermission('EDIT_CATALOG')
  const { status, page, setStatus, setPage, searchText, setSearchText } = useListParams('ACTIVE', filters)
  const query = useDebouncedSearch(searchText)
  const { search } = useLocation()
  const load = useCallback((signal: AbortSignal) => testCasesApi.list(status, page, signal, query), [status, page, query])
  const { state, retry } = useResource(load)

  return (
    <>
      <PageHeading title="Casos de teste"
        action={write && <Link to="/test-cases/new" className="button primary"><Plus size={18} aria-hidden="true" />Novo caso</Link>} />
      <div className="list-toolbar">
        <div className="filters" role="group" aria-label="Estado do caso">
          {filters.map((filter) => (
            <button key={filter} type="button" aria-pressed={status === filter} onClick={() => setStatus(filter)}>
              {labels[filter]}
            </button>
          ))}
        </div>
        <SearchField label="Buscar título ou automação" value={searchText} onChange={setSearchText} />
      </div>
      {state.status === 'loading' && <Loading />}
      {state.status === 'error' && <ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar os casos.')}</ErrorNotice>}
      {state.status === 'ready' && (
        <section className="panel record-panel" aria-label="Lista de casos">
          {state.data.items.length ? (
            <>
              <div className="case-row list-labels" aria-hidden="true"><span>Título</span><span>Automação</span><span>Passos</span><span>Atualização</span><span /></div>
              <ul className="records">
                {state.data.items.map((testCase) => (
                  <li key={testCase.id}>
                    <Link className="case-row record-link" to={'/test-cases/' + testCase.id + '/edit'} state={{ backTo: '/test-cases' + search }}>
                      <span className="record-title">
                        <span className="record-icon"><FileCheck2 size={16} aria-hidden="true" /></span>
                        <strong>{testCase.title}</strong>
                      </span>
                      {testCase.automationRef
                        ? <span className="automation-label">{testCase.automationRef.className}.{testCase.automationRef.testName}</span>
                        : <span className="muted">Manual</span>}
                      <span className="muted">{testCase.steps.length} {testCase.steps.length === 1 ? 'passo' : 'passos'}</span>
                      <time className="muted date" dateTime={testCase.updatedAt}>{formatDate(testCase.updatedAt)}</time>
                      <ChevronRight size={18} className="row-arrow" aria-hidden="true" />
                    </Link>
                  </li>
                ))}
              </ul>
            </>
          ) : <Empty title={query ? 'Nenhum caso encontrado' : status === 'ACTIVE' ? 'Nenhum caso ativo neste filtro' : 'Nenhum caso arquivado neste filtro'} />}
          <Pagination page={state.data.page} totalPages={state.data.totalPages} onChange={setPage} />
        </section>
      )}
    </>
  )
}
