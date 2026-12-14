import { useCallback, useEffect, useState } from 'react'
import { Link, useParams } from 'react-router-dom'
import { getErrorMessage } from '../../shared/api'
import { BackLink, Empty, ErrorNotice, Loading, PageHeading, Pagination } from '../../shared/components'
import { formatDate, isDefectUrl } from '../../shared/format'
import { useResource } from '../../shared/useResource'
import { ImportBadge } from './ImportList'
import { dispositionLabels, importsApi } from './importsApi'
import type { Disposition, ImportStatus, ImportTotals } from './importsApi'

const activeStatuses: ImportStatus[] = ['QUEUED', 'PROCESSING', 'RETRY_SCHEDULED']
const errorLabels: Record<string, string> = {
  JUNIT_XML_INVALID: 'O arquivo não é um XML JUnit válido.',
  JUNIT_REPORT_UNSUPPORTED: 'O arquivo não contém um relatório JUnit compatível com testes.',
  JUNIT_REPORT_LIMIT: 'O relatório excede os limites de processamento.',
  TEST_RUN_CLOSED: 'A rodada foi encerrada antes da aplicação dos resultados.',
  IMPORT_PROCESSING_FAILED: 'Não foi possível processar o relatório após as tentativas.',
}

export function ImportDetailPage() {
  const [copy, setCopy] = useState('')
  const { runId = '', importId = '' } = useParams()
  const load = useCallback((signal: AbortSignal) => importsApi.get(runId, importId, signal), [runId, importId])
  const { state, retry, replace } = useResource(load)
  const [pollError, setPollError] = useState(false)
  const status = state.status === 'ready' ? state.data.status : undefined

  useEffect(() => {
    if (!status || !activeStatuses.includes(status)) return
    let stopped = false
    let timer: ReturnType<typeof setTimeout> | undefined
    let request: AbortController | undefined
    const schedule = () => {
      if (!stopped && document.visibilityState === 'visible') timer = setTimeout(refresh, 3000)
    }
    const refresh = () => {
      if (stopped || document.visibilityState !== 'visible' || request) return
      const control = new AbortController()
      request = control
      importsApi.get(runId, importId, control.signal).then((data) => {
        if (!control.signal.aborted && !stopped) {
          setPollError(false)
          replace(data)
        }
      }, () => {
        if (!control.signal.aborted && !stopped) setPollError(true)
      }).finally(() => {
        if (request === control) request = undefined
        if (!control.signal.aborted) schedule()
      })
    }
    const onVisibility = () => {
      clearTimeout(timer)
      if (document.visibilityState === 'visible') refresh()
      else { request?.abort(); request = undefined }
    }
    document.addEventListener('visibilitychange', onVisibility)
    schedule()
    return () => {
      stopped = true
      clearTimeout(timer)
      request?.abort()
      document.removeEventListener('visibilitychange', onVisibility)
    }
  }, [runId, importId, status, replace])

  const back = <BackLink to={'/runs/' + runId}>Rodada</BackLink>
  if (state.status === 'loading') return <>{back}<Loading /></>
  if (state.status === 'error') return <>{back}<ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar a importação.')}</ErrorNotice></>
  const item = state.data
  return <>
    {back}
    <PageHeading title="Detalhe da importação" action={<button type="button" className="button secondary" onClick={async () => {
      try { await navigator.clipboard.writeText(importId); setCopy('Código copiado.') }
      catch { setCopy('Selecione o código para copiar.') }
    }}>Copiar código da importação</button>} />
    {copy && <p role="status">{copy} <code className="select-id">{importId}</code></p>}
    {pollError && <ErrorNotice retry={() => { setPollError(false); retry() }}>Não foi possível atualizar o estado. A consulta será repetida.</ErrorNotice>}
    <section className="panel import-detail" aria-label="Estado da importação">
      <div className="section-heading"><h2>{item.fileName}</h2><div role="status" aria-live="polite"><ImportBadge status={item.status} /></div></div>
      <dl className="import-meta">
        <div><dt>Enviada em</dt><dd><time dateTime={item.submittedAt}>{formatDate(item.submittedAt)}</time></dd></div>
        <div><dt>Atualizada em</dt><dd><time dateTime={item.updatedAt}>{formatDate(item.updatedAt)}</time></dd></div>
        <div><dt>Tentativas de processamento</dt><dd>{item.processingAttempts}</dd></div>
        {item.nextRetryAt && <div><dt>Próxima tentativa</dt><dd><time dateTime={item.nextRetryAt}>{formatDate(item.nextRetryAt)}</time></dd></div>}
        {item.finishedAt && <div><dt>Finalizada em</dt><dd><time dateTime={item.finishedAt}>{formatDate(item.finishedAt)}</time></dd></div>}
        {item.buildUrl && isDefectUrl(item.buildUrl) && <div><dt>Build</dt><dd><a href={item.buildUrl} target="_blank" rel="noopener noreferrer">Abrir build</a></dd></div>}
      </dl>
      {item.error && <div className="notice error" role="alert">{errorLabels[item.error.code] ?? item.error.detail}</div>}
    </section>
    {item.totals && <ImportSummary totals={item.totals} />}
    {item.status === 'COMPLETED' && <ImportEntries runId={runId} importId={importId} />}
  </>
}

function ImportSummary({ totals }: { totals: ImportTotals }) {
  const counts = [
    ['Total', totals.total], ['Aplicados', totals.applied], ['Ignorados', totals.skipped],
    ['Identificação inválida', totals.invalidIdentity], ['Ambíguos', totals.ambiguous],
    ['Sem vínculo', totals.unmatched], ['Conflitos', totals.conflicts],
  ] as const
  return <section className="imports-section" aria-labelledby="import-summary-heading">
    <h2 id="import-summary-heading">Resumo da importação</h2>
    <dl className="import-totals">{counts.map(([label, count]) => <div className="panel" key={label}><dt>{label}</dt><dd>{count}</dd></div>)}</dl>
  </section>
}

function ImportEntries({ runId, importId }: { runId: string; importId: string }) {
  const [page, setPage] = useState(0)
  const [filter, setFilter] = useState<Disposition | ''>('')
  const load = useCallback((signal: AbortSignal) => importsApi.entries(runId, importId, page, filter, signal), [runId, importId, page, filter])
  const { state, retry } = useResource(load)
  const sourceLabels = { PASSED: 'Aprovado', FAILED: 'Reprovado', SKIPPED: 'Ignorado' }
  return <section className="imports-section" aria-labelledby="entries-heading">
    <div className="section-heading"><h2 id="entries-heading">Entradas do relatório</h2>
      <div className="import-filter"><label htmlFor="entry-filter">Classificação</label>
        <select id="entry-filter" value={filter} onChange={(event) => { setFilter(event.target.value as Disposition | ''); setPage(0) }}>
          <option value="">Todas</option>
          {(Object.keys(dispositionLabels) as Disposition[]).map((value) => <option key={value} value={value}>{dispositionLabels[value]}</option>)}
        </select>
      </div>
    </div>
    <div className="panel record-panel">
      {state.status === 'loading' && <Loading />}
      {state.status === 'error' && <ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar as entradas.')}</ErrorNotice>}
      {state.status === 'ready' && <>
        {state.data.items.length === 0 ? <Empty title="Nenhuma entrada encontrada" /> :
          <ol className="records entry-list">{state.data.items.map((entry) => <li className="import-entry" key={entry.position}>
            <div><strong>{entry.position}. {entry.className ?? 'Classe não informada'} / {entry.testName ?? 'Nome não informado'}</strong>
              <p className="muted">Resultado no arquivo: {sourceLabels[entry.sourceStatus]}</p></div>
            <span className={'badge ' + (entry.disposition === 'APPLIED' ? 'positive' : entry.disposition === 'SKIPPED' ? 'neutral' : 'warning')}>
              {dispositionLabels[entry.disposition]}
            </span>
            {entry.itemId && <Link to={'/runs/' + runId + '#item-' + entry.itemId}>Ver caso da rodada</Link>}
          </li>)}</ol>}
        <Pagination page={page} totalPages={state.data.totalPages} onChange={setPage} />
      </>}
    </div>
  </section>
}
