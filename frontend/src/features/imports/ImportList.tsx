import { FileUp } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { getErrorMessage } from '../../shared/api'
import { Empty, ErrorNotice, Loading, Pagination } from '../../shared/components'
import { formatDate } from '../../shared/format'
import { useResource } from '../../shared/useResource'
import { importsApi, importUrl, statusLabels } from './importsApi'
import type { ImportStatus } from './importsApi'

export function ImportBadge({ status }: { status: ImportStatus }) {
  const tone = status === 'COMPLETED' ? 'positive' : status === 'FAILED' || status === 'REJECTED' ? 'negative'
    : status === 'RETRY_SCHEDULED' ? 'warning' : 'accent'
  return <span className={'badge ' + tone}><span className="status-dot" aria-hidden="true" />{statusLabels[status]}</span>
}

export function ImportList({ runId, open }: { runId: string; open: boolean }) {
  const [page, setPage] = useState(0)
  const load = useCallback((signal: AbortSignal) => importsApi.list(runId, page, signal), [runId, page])
  const { state, retry } = useResource(load)
  return (
    <section className="imports-section" aria-labelledby="imports-heading">
      <div className="section-heading">
        <h2 id="imports-heading">Importações</h2>
        {open && <Link className="button primary" to={'/runs/' + runId + '/imports/new'}>
          <FileUp size={17} aria-hidden="true" />Importar resultados
        </Link>}
      </div>
      <div className="panel record-panel">
        {state.status === 'loading' && <Loading />}
        {state.status === 'error' && <ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar as importações.')}</ErrorNotice>}
        {state.status === 'ready' && <>
          {state.data.items.length === 0 ? <Empty title="Nenhuma importação encontrada" /> :
            <ul className="records import-records">{state.data.items.map((item) => <li key={item.id}>
              <Link className="import-row record-link" to={importUrl(runId, item.id)}>
                <strong>{item.fileName}</strong><ImportBadge status={item.status} />
                <span className="date muted">Enviada em <time dateTime={item.submittedAt}>{formatDate(item.submittedAt)}</time></span>
              </Link>
            </li>)}</ul>}
          <Pagination page={page} totalPages={state.data.totalPages} onChange={setPage} />
        </>}
      </div>
    </section>
  )
}
