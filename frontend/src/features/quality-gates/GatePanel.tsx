import { CheckCircle2, CircleDashed, CircleMinus, CircleX, ShieldCheck } from 'lucide-react'
import { useCallback } from 'react'
import { Link } from 'react-router-dom'
import { ErrorNotice, Loading, Modal } from '../../shared/components'
import { formatDate } from '../../shared/format'
import { useResource } from '../../shared/useResource'
import { compareUrl } from '../comparison/comparisonApi'
import { getReport } from './qualityApi'
import type { Decision, Report, Rule } from './qualityApi'

const decisions = {
  NOT_EVALUATED: ['Sem avaliação', CircleMinus],
  PENDING: ['Em avaliação', CircleDashed],
  PASSED: ['Aprovado', CheckCircle2],
  FAILED: ['Reprovado', CircleX],
} as const
const titles = {
  PENDING_ITEMS: 'Pendentes', ACTIVE_IMPORTS: 'Importações ativas', PASS_RATE: 'Aprovação',
  BLOCKED: 'Bloqueados', REGRESSIONS: 'Regressões',
}

export function DecisionLabel({ decision }: { decision: Decision }) {
  const [name, Icon] = decisions[decision]
  return <span className={'decision ' + decision}><Icon size={14} aria-hidden="true" />{name}</span>
}

function Measurement({ rule }: { rule: Rule }) {
  const Icon = rule.status === 'PASSED' ? CheckCircle2 : rule.status === 'FAILED' ? CircleX : CircleMinus
  const rate = rule.code === 'PASS_RATE'
  const value = rule.observed === null ? '—' : rule.observed.toLocaleString('pt-BR', { maximumFractionDigits: 2 }) + (rate ? '%' : '')
  const detail = rule.reason === 'NO_BASELINE' ? 'Sem referência'
    : rule.reason === 'NO_COMPARABLE_CASES' ? 'Sem pares comparáveis'
    : rule.reason === 'NO_CONCLUSIVE_RESULTS' ? 'Sem conclusivos'
    : rate ? 'Mínimo de ' + rule.limit + '%' : 'Limite de ' + rule.limit
  return <div className={'gate-rule ' + rule.status}>
    <dt>{titles[rule.code]}</dt>
    <dd><strong>{value}</strong><Icon size={17} aria-label={rule.status === 'FAILED' ? 'Regra reprovada'
      : rule.status === 'PASSED' ? 'Regra aprovada' : 'Não aplicável'} /></dd>
    <dd>{detail}</dd>
  </div>
}

export function GatePanel({ runId, baseline }: { runId: string; baseline?: string }) {
  const load = useCallback((signal: AbortSignal) => getReport(runId, signal), [runId])
  const { state, retry } = useResource(load)
  if (state.status === 'loading') return <Loading />
  if (state.status === 'error') return <ErrorNotice retry={retry}>Não foi possível consultar o parecer.</ErrorNotice>
  const report = state.data
  if (baseline && baseline !== report.baselineId) return <p className="muted">Comparação exploratória · este par não define o parecer da rodada.</p>
  if (!report.policy) return <p className="muted legacy-note">Sem avaliação · rodada encerrada antes da adoção da política.</p>
  return <section className="panel gate-panel" aria-label="Parecer de qualidade">
    <div className="section-heading">
      <h2><ShieldCheck size={19} aria-hidden="true" />{report.phase === 'PREVIEW' ? 'Prévia do parecer' : 'Parecer de qualidade'}</h2>
      <DecisionLabel decision={report.decision} />
    </div>
    <div className="gate-meta">
      <Link to="/policy">Política</Link> · revisão aplicada {report.policy.revision}
      {report.evaluatedAt && ' · ' + formatDate(report.evaluatedAt)}
      {report.phase === 'PREVIEW' && <button type="button" className="text-button no-print" onClick={retry}>Atualizar prévia</button>}
    </div>
    <dl className="gate-grid">{report.rules.map(r => <Measurement rule={r} key={r.code} />)}</dl>
    <Evidence report={report} />
  </section>
}

function Evidence({ report }: { report: Report }) {
  return <div className="gate-evidence">
    <span>Aprovações entre conclusivos · {report.summary.passed} de {report.summary.passed + report.summary.failed}</span>
    {report.baselineId && <>
      <span>{report.comparableCount} {report.comparableCount === 1 ? 'caso comparável' : 'casos comparáveis'}</span>
      <Link className="no-print" to={compareUrl(report.baselineId, report.runId) + (report.regressionCaseIds.length ? '&change=REGRESSION' : '')}>
        {report.regressionCaseIds.length ? 'Ver regressões' : 'Ver referência'}
      </Link>
    </>}
  </div>
}

export function CloseReview({ runId, cancel, confirm }: { runId: string; cancel: () => void; confirm: () => void }) {
  const load = useCallback((signal: AbortSignal) => getReport(runId, signal), [runId])
  const { state, retry } = useResource(load)
  const review = state.status === 'ready' ? state.data : null
  const active = !!review?.activeImports
  return <Modal title="Encerrar esta rodada?" onClose={cancel}>
    {state.status === 'loading' && <Loading />}
    {state.status === 'error' && <ErrorNotice retry={retry}>Não foi possível atualizar a prévia.</ErrorNotice>}
    {review && <p>{review.summary.pending ? 'Há resultados pendentes. Atualize a rodada antes de encerrar.' : active
      ? 'Há uma importação ativa. Encerrar agora reprova o parecer em definitivo e impede a aplicação dos resultados pendentes.'
      : review.rules.some(rule => rule.status === 'FAILED') ? 'A prévia indica reprovação. A decisão final ficará registrada no encerramento.'
        : 'A rodada ficará disponível no histórico em modo de consulta.'}</p>}
    <div className="actions">
      <button type="button" autoFocus className="button secondary" onClick={cancel}>{active ? 'Aguardar' : 'Cancelar'}</button>
      {review && !review.summary.pending && <button type="button" className="button primary" onClick={confirm}>
        {active ? 'Encerrar mesmo assim' : 'Confirmar encerramento'}
      </button>}
    </div>
  </Modal>
}
