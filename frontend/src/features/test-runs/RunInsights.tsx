import { ChartNoAxesCombined, ChartPie, Info } from 'lucide-react'
import { useState } from 'react'
import type { RunOverview, RunSummary } from './testRunsApi'
import './insights.css'

const outcomes = [
  ['passed', 'Aprovados'], ['failed', 'Reprovados'], ['blocked', 'Bloqueados'], ['pending', 'Pendentes'],
] as const

const percent = new Intl.NumberFormat('pt-BR', { style: 'percent', maximumFractionDigits: 1 })

export function RunInsights({ recent }: { recent: RunOverview[] }) {
  const [limit, setLimit] = useState(8)
  const runs = recent.slice(0, limit)
  if (runs.length === 0) return null
  return (
    <section className="insights" aria-label="Indicadores das rodadas mais recentes">
      <div className="panel chart-panel">
        <div className="section-heading">
          <h2><ChartNoAxesCombined aria-hidden="true" size={19} />Taxa de aprovação
            <span className="chart-help" tabIndex={0} role="note" aria-describedby="approval-formula">
              <Info size={15} aria-hidden="true" />
              <span id="approval-formula" className="chart-tooltip">Aprovados entre os casos aprovados e reprovados de cada rodada.</span>
            </span>
          </h2>
          <select aria-label="Quantidade de rodadas nos gráficos" value={limit}
            onChange={(event) => setLimit(Number(event.target.value))}>
            {[4, 8, 12].map((value) => <option key={value} value={value}>Últimas {value}</option>)}
          </select>
        </div>
        <ApprovalTrend runs={runs.toReversed()} />
      </div>
      <div className="panel chart-panel">
        <div className="section-heading">
          <h2><ChartPie aria-hidden="true" size={18} />Resultados</h2>
          <span className="muted">{runs.length === 1 ? '1 rodada' : runs.length + ' rodadas'}</span>
        </div>
        <Distribution runs={runs} />
      </div>
    </section>
  )
}

function approval({ passed, failed }: RunSummary) {
  return passed + failed > 0 ? passed / (passed + failed) : null
}

function ApprovalTrend({ runs }: { runs: RunOverview[] }) {
  const points = runs.map(({ summary }, index) => ({
    x: (index + 0.5) * 100 / runs.length,
    rate: approval(summary),
  }))

  if (points.every(({ rate }) => rate === null)) {
    return <div className="empty muted">A taxa aparece após a primeira aprovação ou reprovação.</div>
  }

  return <div className="trend">
    {[100, 75, 50, 25, 0].map((tick) =>
      <div className="grid-line" key={tick} style={{ bottom: tick + '%' }}><span>{tick}%</span></div>)}
    <svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
      <defs>
        <linearGradient id="trend-fill" x1="0" x2="0" y1="0" y2="100" gradientUnits="userSpaceOnUse">
          <stop stopColor="var(--chart-ink)" stopOpacity=".21" />
          <stop offset="1" stopColor="var(--chart-ink)" stopOpacity=".015" />
        </linearGradient>
      </defs>
      {points.map(({ x, rate }, index) => {
        const next = points[index + 1]
        if (rate === null || next?.rate == null) return null
        const start = 100 * (1 - rate)
        const end = 100 * (1 - next.rate)
        const middle = (x + next.x) / 2
        const line = `M ${x} ${start} C ${middle} ${start} ${middle} ${end} ${next.x} ${end}`
        return <g key={index}>
          <path d={`${line} L ${next.x} 100 L ${x} 100 Z`} fill="url(#trend-fill)" />
          <path d={line} stroke="var(--chart-ink)" strokeWidth="2.7" fill="none" vectorEffect="non-scaling-stroke" />
        </g>
      })}
    </svg>
    <div className="trend-points">
      {runs.map((run, index) => {
        const { rate } = points[index]
        const label = rate === null ? 'Sem resultado conclusivo' : percent.format(rate)
        return <div className="trend-point" key={run.id} tabIndex={0} role="img" aria-label={run.version + ' · ' + label}
          data-align={points[index].x <= 50 ? 'start' : 'end'}>
          {rate !== null ? <span className="trend-dot" style={{ bottom: rate * 100 + '%' }} /> :
            <span className="no-rate">—</span>}
          <span className="version-label">{run.version}</span>
          <span className="chart-tooltip">{run.version}<strong>{label}</strong></span>
        </div>
      })}
    </div>
  </div>
}

function Distribution({ runs }: { runs: RunOverview[] }) {
  const total = runs.reduce((sum, run) => sum + run.summary.total, 0)
  const segments = outcomes.map(([key, label]) => ({
    key, label, count: runs.reduce((sum, run) => sum + run.summary[key], 0),
  }))
  let angle = 0
  const stops = segments.filter(({ count }) => count > 0).map(({ key, count }) => {
    const from = angle
    angle += count * 360 / total
    return 'var(--' + key + ') ' + from + 'deg ' + angle + 'deg'
  })

  const background = stops.length === 1
    ? 'var(--' + segments.find((segment) => segment.count > 0)?.key + ')'
    : 'conic-gradient(' + stops.join(',') + ')'

  return <div className="distribution">
    <div className="donut" style={{ background }}>
      <div><strong>{total}</strong><span>Casos</span></div>
    </div>
    <dl>{segments.map(({ key, label, count }) => (
      <div key={key}>
        <dt><span style={{ background: 'var(--' + key + ')' }} />{label}</dt>
        <dd>{count}</dd>
        <dd>{percent.format(count / total)}</dd>
      </div>
    ))}</dl>
  </div>
}
