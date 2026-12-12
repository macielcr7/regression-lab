import { LockKeyhole, NotebookPen } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { useLocation, useParams } from 'react-router-dom'
import { getErrorMessage } from '../../shared/api'
import { BackLink, ConfirmDialog, ErrorNotice, Loading, PageHeading } from '../../shared/components'
import { formatDate } from '../../shared/format'
import { useResource } from '../../shared/useResource'
import { ImportList } from '../imports/ImportList'
import { AttemptHistory } from './AttemptHistory'
import { RecordTestResultForm } from './RecordTestResultForm'
import { ResultBadge, RunBadge, RunProgress, RunTotals } from './RunIndicators'
import { testRunsApi } from './testRunsApi'
import type { ResultInput } from './testRunsApi'

export function TestRunPage() {
  const { runId = '' } = useParams()
  const { state: locationState, hash } = useLocation() as { state: { backTo?: string } | null; hash: string }
  const load = useCallback((signal: AbortSignal) => testRunsApi.get(runId, signal), [runId])
  const { state, retry, replace } = useResource(load)
  const [editing, setEditing] = useState<string>()
  const [saving, setSaving] = useState(false)
  const [confirmation, setConfirmation] = useState(false)
  const [closing, setClosing] = useState(false)
  const [notice, setNotice] = useState<string>()
  const back = <BackLink to={locationState?.backTo ?? '/runs'}>Rodadas</BackLink>

  useEffect(() => {
    if (state.status === 'ready' && hash.startsWith('#item-')) document.getElementById(hash.slice(1))?.focus()
  }, [state.status, hash])

  if (state.status === 'loading') return <>{back}<Loading /></>
  if (state.status === 'error') return <>{back}<ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar a rodada.')}</ErrorNotice></>

  const run = state.data
  const open = run.status === 'OPEN'
  const canClose = open && run.summary.pending === 0 && !saving && !editing && !closing

  async function record(itemId: string, input: ResultInput, revision: string, key: string) {
    replace(await testRunsApi.record(runId, itemId, input, revision, key))
    setEditing(undefined)
    setNotice(undefined)
  }

  async function consult(itemId: string) {
    const latest = await testRunsApi.get(runId)
    const item = latest.items.find((candidate) => candidate.id === itemId)
    if (!item) throw new Error('O item já não faz parte da rodada.')
    return { item, closed: latest.status === 'CLOSED' }
  }

  async function close() {
    setConfirmation(false)
    if (!canClose) return
    setClosing(true)
    setNotice(undefined)
    try {
      replace(await testRunsApi.close(runId))
    } catch (error) {
      setNotice(getErrorMessage(error, 'Não foi possível encerrar a rodada.'))
      retry()
    } finally {
      setClosing(false)
    }
  }

  return (
    <>
      {back}
      <PageHeading title={'Rodada ' + run.version}
        action={open && <button className="button primary" disabled={!canClose} onClick={() => setConfirmation(true)}
          aria-describedby={run.summary.pending > 0 ? 'pending-description' : undefined}>
          <LockKeyhole size={17} aria-hidden="true" />{closing ? 'Encerrando…' : 'Encerrar rodada'}
        </button>} />
      {notice && <ErrorNotice>{notice}</ErrorNotice>}
      <section className="panel run-summary" aria-label="Progresso da rodada">
        <div className="summary-heading">
          <div className="run-meta">
            <RunBadge status={run.status} />
            <span className="muted">Aberta em <time dateTime={run.openedAt}>{formatDate(run.openedAt)}</time></span>
            {run.closedAt && <span className="muted">Encerrada em <time dateTime={run.closedAt}>{formatDate(run.closedAt)}</time></span>}
          </div>
          <RunProgress summary={run.summary} />
        </div>
        <RunTotals summary={run.summary} />
        {open && run.summary.pending > 0 && <p id="pending-description" className="muted summary-note">Resolva todos os itens para encerrar a rodada.</p>}
      </section>
      <ImportList runId={runId} open={open} />
      <section className="items-section" aria-labelledby="run-items">
        <h2 id="run-items">Casos da rodada</h2>
        {run.items.map((item) => (
          <article key={item.id} id={'item-' + item.id} tabIndex={-1} className="panel run-item">
            <div className="item-heading">
              <div>
                <h3>{item.position}. {item.title}</h3>
                <ResultBadge status={item.status} />
              </div>
              {open && editing !== item.id && <button type="button" className="button secondary"
                aria-label={(item.status === 'PENDING' ? 'Registrar resultado de ' : 'Registrar nova tentativa de ') + item.title}
                disabled={saving || closing} onClick={() => setEditing(item.id)}>
                <NotebookPen size={16} aria-hidden="true" />{item.status === 'PENDING' ? 'Registrar resultado' : 'Registrar nova tentativa'}
              </button>}
            </div>
            <details open={item.position === 1 || undefined}>
              <summary>Passos e resultado esperado</summary>
              <ol className="steps-view">{item.steps.map((step, index) => <li key={index}>{step}</li>)}</ol>
              <div className="expected"><strong>Resultado esperado</strong><p>{item.expectedResult}</p></div>
            </details>
            {item.note && <div className="result-note"><strong>Observação</strong><p>{item.note}</p></div>}
            {item.recordedAt && <p className="muted recorded-at">Resultado registrado em <time dateTime={item.recordedAt}>{formatDate(item.recordedAt)}</time></p>}
            <AttemptHistory runId={runId} itemId={item.id} count={item.attemptCount} initialExpanded={hash === '#item-' + item.id} />
            {open && editing === item.id && (
              <RecordTestResultForm key={item.id} item={item} onSave={(input, revision, key) => record(item.id, input, revision, key)}
                onConsult={() => consult(item.id)}
                onCancel={() => setEditing(undefined)} onBusy={setSaving} onClosed={(message) => {
                  setEditing(undefined)
                  setNotice(message)
                  retry()
                }} />
            )}
          </article>
        ))}
      </section>
      {confirmation && <ConfirmDialog title="Encerrar esta rodada?" confirmLabel="Confirmar encerramento"
        onCancel={() => setConfirmation(false)} onConfirm={close}>
        A rodada ficará disponível no histórico em modo de consulta.
      </ConfirmDialog>}
    </>
  )
}
