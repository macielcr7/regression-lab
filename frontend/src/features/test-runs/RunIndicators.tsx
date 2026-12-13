import { Check, CircleCheck, CircleDashed, CircleX, LockKeyhole, OctagonAlert, X } from 'lucide-react'
import type { ItemStatus, RunStatus, RunSummary } from './testRunsApi'

const results = {
  PENDING: { label: 'Pendente', className: 'neutral', icon: CircleDashed },
  PASSED: { label: 'Aprovado', className: 'positive', icon: Check },
  FAILED: { label: 'Reprovado', className: 'negative', icon: X },
  BLOCKED: { label: 'Bloqueado', className: 'warning', icon: OctagonAlert },
}

export function ResultBadge({ status }: { status: ItemStatus }) {
  const { label, className, icon: Icon } = results[status]
  return <span className={'badge ' + className}><Icon size={14} aria-hidden="true" />{label}</span>
}

export function RunBadge({ status }: { status: RunStatus }) {
  return status === 'OPEN'
    ? <span className="badge accent"><span className="status-dot" />Aberta</span>
    : <span className="badge neutral"><LockKeyhole size={13} aria-hidden="true" />Encerrada</span>
}

export function RunProgress({ summary }: { summary: RunSummary }) {
  const completed = summary.total - summary.pending
  return (
    <div className="run-progress">
      <progress value={completed} max={summary.total} aria-label="Progresso da rodada" />
      <span>{completed}/{summary.total}</span>
    </div>
  )
}

export function ResultCounts({ summary }: { summary: RunSummary }) {
  return (
    <span className="result-counts">
      <span className="positive"><CircleCheck size={15} aria-hidden="true" />{summary.passed}<span className="sr-only"> aprovados</span></span>
      <span className="negative"><CircleX size={15} aria-hidden="true" />{summary.failed}<span className="sr-only"> reprovados</span></span>
      <span className="warning"><OctagonAlert size={15} aria-hidden="true" />{summary.blocked}<span className="sr-only"> bloqueados</span></span>
    </span>
  )
}

export function RunTotals({ summary }: { summary: RunSummary }) {
  return (
    <dl className="run-totals" aria-label="Resumo dos resultados" aria-live="polite">
      <div><dt>Pendentes</dt><dd>{summary.pending}</dd></div>
      <div className="positive"><dt>Aprovados</dt><dd>{summary.passed}</dd></div>
      <div className="negative"><dt>Reprovados</dt><dd>{summary.failed}</dd></div>
      <div className="warning"><dt>Bloqueados</dt><dd>{summary.blocked}</dd></div>
    </dl>
  )
}
