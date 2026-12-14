import { GatePanel } from '../quality-gates/GatePanel'
import { ArrowLeftRight, ChevronDown, ExternalLink, Printer, RefreshCw } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link, Navigate, useLocation, useSearchParams } from 'react-router-dom'
import { getErrorMessage } from '../../shared/api'
import { Empty, ErrorNotice, Loading, PageHeading } from '../../shared/components'
import { formatDate } from '../../shared/format'
import { useResource } from '../../shared/useResource'
import { ResultBadge } from '../test-runs/RunIndicators'
import { testRunsApi } from '../test-runs/testRunsApi'
import { compareRuns, compareUrl } from './comparisonApi'
import type { Change, ComparedItem, Comparison, ComparedRun, SnapshotField } from './comparisonApi'
import { RunPicker } from './RunPicker'
import './comparison.css'

const changes: Record<Change, string> = {
  REGRESSION: 'Regressão',
  RECOVERED: 'Recuperação',
  STILL_FAILING: 'Falha persistente',
  STABLE: 'Estável',
  INCONCLUSIVE: 'Inconclusivo',
  MODIFIED: 'Caso alterado',
  ADDED: 'Adicionado',
  REMOVED: 'Removido',
}

const fields: Record<SnapshotField, string> = {
  TITLE: 'título',
  STEPS: 'passos',
  EXPECTED_RESULT: 'resultado esperado',
  AUTOMATION_REF: 'vínculo de automação',
}
const formatFields = new Intl.ListFormat('pt-BR')

const highlights = [
  ['REGRESSION', 'Regressões', 'negative'],
  ['RECOVERED', 'Recuperações', 'positive'],
  ['STILL_FAILING', 'Falhas persistentes', 'warning'],
  ['INCONCLUSIVE', 'Inconclusivos', 'neutral'],
] as const

type Side = 'baseline' | 'current'

export function ComparisonPage() {
  const [params] = useSearchParams()
  const baseline = params.get('baseline')
  const current = params.get('current')
  if (!baseline || !current) return <InitialComparison />
  return <Report key={baseline + current} baseline={baseline} current={current} />
}

function InitialComparison() {
  const load = useCallback((signal: AbortSignal) => testRunsApi.list(undefined, 0, signal, undefined, 2), [])
  const { state, retry } = useResource(load)
  if (state.status === 'loading') return <Loading />
  if (state.status === 'error') return <ErrorNotice retry={retry}>Não foi possível carregar as rodadas.</ErrorNotice>
  const { items } = state.data
  if (items.length < 2) return <>
    <PageHeading title="Comparar rodadas" />
    <section className="panel">
      <Empty title="São necessárias duas rodadas para comparar resultados">
        <p className="muted">Inclua os mesmos casos nas duas versões para acompanhar as mudanças.</p>
        <Link className="button primary" to="/runs/new">Nova rodada</Link>
      </Empty>
    </section>
  </>
  return <Navigate replace to={compareUrl(items[1].id, items[0].id)} />
}

function Report({ baseline, current }: { baseline: string; current: string }) {
  const load = useCallback((signal: AbortSignal) => compareRuns(baseline, current, signal), [baseline, current])
  const { state, retry } = useResource(load)
  const [picker, setPicker] = useState<Side>()
  const [, setParams] = useSearchParams()
  if (state.status === 'loading') return <Loading />
  if (state.status === 'error') return <>
    <ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível comparar as rodadas.')}</ErrorNotice>
    <Link to="/compare">Usar as duas rodadas mais recentes</Link>
  </>
  const comparison = state.data
  return (
    <>
      <h1 className="print-title">Regression Lab · Comparação de rodadas</h1>
      <PageHeading title="Comparar rodadas"
        action={<div className="actions no-print">
          <button type="button" className="button secondary" onClick={retry}><RefreshCw size={16} />Atualizar</button>
          <button type="button" className="button primary" onClick={() => window.print()}>
            <Printer size={16} />Imprimir relatório
          </button>
        </div>} />
      <div className="panel compare-pair">
        <RunChoice label="Rodada de referência" run={comparison.baseline} onClick={() => setPicker('baseline')} />
        <Link className="button secondary icon-button no-print" to={compareUrl(current, baseline)} aria-label="Inverter rodadas">
          <ArrowLeftRight size={17} />
        </Link>
        <RunChoice label="Rodada atual" run={comparison.current} onClick={() => setPicker('current')} />
      </div>
      {picker && <RunPicker title={picker === 'baseline' ? 'Escolher referência' : 'Escolher rodada atual'}
        selected={comparison[picker].id} excluded={picker === 'baseline' ? current : baseline}
        onClose={() => setPicker(undefined)}
        onSelect={(id) => {
          setPicker(undefined)
          setParams({ baseline, current, [picker]: id })
        }} />}
      <GatePanel runId={current} baseline={baseline} key={current + baseline} />
      <ComparisonResults comparison={comparison} />
    </>
  )
}

function RunChoice({ label, run, onClick }: { label: string; run: ComparedRun; onClick: () => void }) {
  return <button type="button" className="run-choice" onClick={onClick}>
    <span>{label}</span><strong>{run.version}</strong>
    <small>{run.status === 'OPEN' ? 'Aberta' : 'Encerrada'} · {formatDate(run.openedAt)} · {run.id.slice(0, 8)}</small>
    <ChevronDown size={18} aria-hidden="true" />
  </button>
}

function ComparisonResults({ comparison }: { comparison: Comparison }) {
  const { baseline, current, entries } = comparison
  const [params, setParams] = useSearchParams()
  const selected = params.get('change')
  const filter = selected && Object.hasOwn(changes, selected) ? selected as Change : ''
  const filtered = entries.filter((entry) => !filter || entry.change === filter)

  function show(change: string) {
    const next = new URLSearchParams(params)
    if (change) next.set('change', change)
    else next.delete('change')
    setParams(next, { replace: true })
  }

  return <>
    <div className="comparison-summary" role="group" aria-label="Filtrar mudanças">
      {highlights.map(([change, label, tone]) =>
        <button key={change} type="button" aria-pressed={filter === change} className={'panel ' + tone}
          onClick={() => show(filter === change ? '' : change)}>
          <span>{label}</span><strong>{entries.filter((entry) => entry.change === change).length}</strong>
        </button>)}
    </div>
    <div className="section-heading comparison-head">
      <h2>Casos comparados <span className="section-count">{filtered.length} de {entries.length}</span></h2>
      <span className="print-filter">{filter ? changes[filter] : 'Todas as mudanças'}</span>
      <select className="compact no-print" aria-label="Filtrar por mudança" value={filter} onChange={(event) => show(event.target.value)}>
        <option value="">Todas as mudanças</option>
        {Object.entries(changes).map(([change, label]) => <option key={change} value={change}>{label}</option>)}
      </select>
    </div>
    <section className="panel record-panel" aria-label="Resultados por caso">
      {filtered.length === 0 ? <Empty title="Nenhum caso com essa mudança">
        <button className="text-button" type="button" onClick={() => show('')}>Ver todos os casos</button>
      </Empty> : <>
        <div className="comparison-row list-labels" aria-hidden="true">
          <span>Caso de teste</span><span>Referência</span><span>Atual</span><span>Mudança</span>
        </div>
        <ul className="records">
          {filtered.map((entry) => (
            <li key={entry.caseId} className="comparison-row">
              <div>
                <strong>{entry.current?.title ?? entry.baseline?.title}</strong>
                {entry.change === 'MODIFIED' && <small>
                  Mudanças em {formatFields.format(entry.changedFields.map((field) => fields[field]))}.
                </small>}
                {entry.changedFields.includes('TITLE') && <small>Título anterior · {entry.baseline?.title}</small>}
                {entry.current?.note && <small>{entry.current.note}</small>}
              </div>
              <ComparedResult run={baseline} item={entry.baseline} label="Referência" />
              <ComparedResult run={current} item={entry.current} label="Atual" />
              <strong className={'change ' + entry.change.toLowerCase()}>{changes[entry.change]}</strong>
            </li>
          ))}
        </ul>
      </>}
    </section>
  </>
}

function ComparedResult({ run, item, label }: { run: ComparedRun; item: ComparedItem | null; label: string }) {
  const location = useLocation()
  return <div className="compared-result">
    <small>{label}</small>
    {item ? <Link to={'/runs/' + run.id + '#item-' + item.itemId} state={{ backTo: location.pathname + location.search }}>
      <span className="sr-only">{item.title} · {label} · </span>
      <ResultBadge status={item.status} />
      <span className="sr-only"> · {item.attemptCount} {item.attemptCount === 1 ? 'tentativa' : 'tentativas'}</span>
      <ExternalLink className="no-print" size={13} aria-hidden="true" />
    </Link> : <span className="muted">Ausente</span>}
  </div>
}
