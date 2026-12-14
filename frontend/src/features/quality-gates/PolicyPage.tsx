import { useState } from 'react'
import { ApiError, getErrorMessage } from '../../shared/api'
import { BackLink, ConfirmDialog, ErrorNotice, Loading, PageHeading } from '../../shared/components'
import { useResource } from '../../shared/useResource'
import { usePermission } from '../session/access'
import { getPolicy, savePolicy } from './qualityApi'
import type { Policy } from './qualityApi'

export function PolicySummary({ policy }: { policy: Policy }) {
  return <p className="muted policy-summary">Revisão {policy.revision} · Aprovação mínima de {policy.minPassPercent}%
    {' · '}Até {policy.maxBlocked} {policy.maxBlocked === 1 ? 'bloqueio' : 'bloqueios'} e {policy.maxRegressions} {policy.maxRegressions === 1 ? 'regressão' : 'regressões'}
    {' · '}Referência {policy.requireBaseline ? 'obrigatória' : 'opcional'}</p>
}

const controls = [
  ['minPassPercent', 'Aprovação mínima (%)', 1, 100],
  ['maxBlocked', 'Máximo de bloqueados', 0, 50],
  ['maxRegressions', 'Máximo de regressões', 0, 50],
] as const

export function PolicyPage() {
  const { state, retry, replace } = useResource(getPolicy, { preserveDraft: true })
  const manage = usePermission('MANAGE_POLICY')
  const [draft, setDraft] = useState<Policy>()
  const [conflict, setConflict] = useState(false)
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)
  const [notice, setNotice] = useState('')
  const [saved, setSaved] = useState(false)
  if (state.status === 'loading') return <Loading />
  if (state.status === 'error') return <ErrorNotice retry={retry}>Não foi possível consultar a política.</ErrorNotice>
  const { data, headers } = state.data
  const policy = draft ?? data
  const valid = controls.every(([field, , min, max]) => Number.isInteger(policy[field]) && policy[field] >= min && policy[field] <= max)

  async function publish() {
    setBusy(true)
    setConfirming(false)
    setNotice('')
    try {
      const response = await savePolicy(policy, headers.get('ETag') ?? '')
      replace(response)
      setDraft(undefined)
      setSaved(true)
    } catch (error) {
      if (error instanceof ApiError && error.status === 412) {
        setConflict(true)
        try { replace(await getPolicy()) } catch { retry() }
      } else setNotice(getErrorMessage(error, 'Não foi possível aplicar a política.'))
    } finally {
      setBusy(false)
    }
  }

  return <>
    <BackLink to="/runs">Rodadas</BackLink>
    <PageHeading title="Política de qualidade" description="Cada rodada mantém as regras vigentes na abertura." />
    <section className="panel form-panel policy-editor">
      <h2>Regras de aprovação</h2>
      <PolicySummary policy={data} />
      {saved && !draft && <p role="status">Política salva para as próximas rodadas.</p>}
      {notice && <ErrorNotice>{notice}</ErrorNotice>}
      {conflict && <div className="policy-conflict" role="alert">
        <p>Outra revisão foi publicada. Compare os valores acima com o rascunho abaixo.</p>
        <div className="actions">
          <button className="button secondary" onClick={() => { setDraft(undefined); setConflict(false) }}>Usar revisão atual</button>
          <button className="button secondary" onClick={() => setConflict(false)}>Manter meu rascunho</button>
        </div>
      </div>}
      <p className="muted">A taxa considera somente aprovações e reprovações. Sem resultados conclusivos, a rodada reprova.</p>
      <div className="gate-fields">{controls.map(([field, label, min, max]) => <label key={field}>
        {label}<input type="number" disabled={!manage || busy} min={min} max={max}
          value={Number.isNaN(policy[field]) ? '' : policy[field]}
          onChange={event => setDraft({ ...policy, [field]: event.target.valueAsNumber })} />
        <small className="muted">De {min} a {max}</small>
      </label>)}</div>
      <label className="check-option"><input type="checkbox" disabled={!manage || busy} checked={policy.requireBaseline}
        onChange={event => setDraft({ ...policy, requireBaseline: event.target.checked })} />Exigir rodada de referência</label>
      <p className="muted">Encerre ao menos uma rodada antes de exigir uma referência. A comparação usa casos idênticos com resultados conclusivos.</p>
      {manage && <div className="actions">
        <button className="button secondary" disabled={busy || !draft} onClick={() => { setDraft(undefined); setConflict(false) }}>Descartar</button>
        <button className="button primary" disabled={!valid || busy || !draft || conflict} onClick={() => setConfirming(true)}>
          Aplicar às próximas rodadas
        </button>
      </div>}
    </section>
    {confirming && <ConfirmDialog title="Publicar política?" confirmLabel="Aplicar às próximas rodadas"
      onConfirm={publish} onCancel={() => setConfirming(false)}>
      As rodadas abertas e os pareceres já emitidos serão preservados.
    </ConfirmDialog>}
  </>
}
