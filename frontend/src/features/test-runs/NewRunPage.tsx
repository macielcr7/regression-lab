import { RunPicker } from '../comparison/RunPicker'
import { PolicySummary } from '../quality-gates/PolicyPage'
import { getPolicy } from '../quality-gates/qualityApi'
import { ArrowRight, ClipboardList, X } from 'lucide-react'
import { useCallback, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { testCasesApi } from '../test-cases/testCasesApi'
import type { TestCase } from '../test-cases/testCasesApi'
import { ApiError, fieldValidationMessage, getErrorMessage } from '../../shared/api'
import { BackLink, Empty, ErrorNotice, FieldError, Loading, PageHeading, Pagination, SearchField } from '../../shared/components'
import { isRequiredText } from '../../shared/format'
import { useDebouncedSearch } from '../../shared/useDebouncedSearch'
import { useResource } from '../../shared/useResource'
import { useWriteKey } from '../../shared/useWriteKey'
import { testRunsApi } from './testRunsApi'

export function NewRunPage() {
  const navigate = useNavigate()
  const policy = useResource(getPolicy)
  const [baseline, setBaseline] = useState<{ id: string; version: string }>()
  const [choosing, setChoosing] = useState(false)
  const [version, setVersion] = useState('')
  const [page, setPage] = useState(0)
  const [searchText, setSearchText] = useState('')
  const query = useDebouncedSearch(searchText)
  const [selection, setSelection] = useState<TestCase[]>([])
  const [fields, setFields] = useState<{ version?: string; caseIds?: string }>({})
  const [notice, setNotice] = useState<string>()
  const [saving, setSaving] = useState(false)
  const load = useCallback((signal: AbortSignal) => testCasesApi.list('ACTIVE', page, signal, query), [page, query])
  const { state, retry } = useResource(load)
  const writeKey = useWriteKey()

  function toggle(testCase: TestCase) {
    writeKey.reset()
    setSelection((current) => current.some(({ id }) => id === testCase.id)
      ? current.filter(({ id }) => id !== testCase.id)
      : [...current, testCase])
    setFields((current) => ({ ...current, caseIds: undefined }))
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (saving || policy.state.status !== 'ready') return
    if (policy.state.data.data.requireBaseline && !baseline) {
      setNotice('Escolha uma rodada de referência.')
      return
    }

    const nextFields = {
      version: isRequiredText(version, 64) ? undefined : 'Informe uma versão de até 64 caracteres.',
      caseIds: selection.length > 0 ? undefined : 'Selecione pelo menos um caso.',
    }
    setFields(nextFields)
    setNotice(undefined)
    if (nextFields.version || nextFields.caseIds) return

    setSaving(true)
    try {
      const run = await testRunsApi.open(version, selection.map(({ id }) => id), writeKey.get(), baseline?.id)
      navigate('/runs/' + run.id)
    } catch (error) {
      if (error instanceof ApiError && error.problem.code === 'GATE_BASELINE_REQUIRED') policy.retry()
      if (error instanceof ApiError && error.problem.code === 'TEST_CASE_UNAVAILABLE') {
        const unavailable = new Set(error.problem.unavailableCaseIds ?? [])
        const titles = selection.filter(({ id }) => unavailable.has(id)).map(({ title }) => title)
        setSelection((current) => current.filter(({ id }) => !unavailable.has(id)))
        const detail = titles.length ? 'Casos indisponíveis: ' + titles.join(', ') + '.' : ''
        setNotice((detail + ' ' + getErrorMessage(error, 'Revise a seleção.')).trim())
        writeKey.reset()
        retry()
      } else {
        const versionError = fieldValidationMessage(error, 'version')
        const caseError = fieldValidationMessage(error, 'caseIds')
        setFields({ version: versionError, caseIds: caseError })
        if (!versionError && !caseError) {
          setNotice(getErrorMessage(error, 'Não foi possível confirmar a abertura. Você pode reenviar os mesmos dados.'))
        }
      }
    } finally {
      setSaving(false)
    }
  }

  return (
    <>
      <BackLink to="/runs">Rodadas</BackLink>
      <PageHeading title="Nova rodada" description="Informe a versão e escolha os casos que serão executados." />
      <form onSubmit={submit} noValidate className="form-layout">
        {notice && <ErrorNotice>{notice}</ErrorNotice>}
        <section className="panel form-panel">
          <label htmlFor="run-version">Versão</label>
          <input id="run-version" value={version} placeholder="Ex. v1.2.0" aria-required
            onChange={(event) => {
              writeKey.reset()
              setVersion(event.target.value)
              setFields((current) => ({ ...current, version: undefined }))
            }}
            aria-invalid={!!fields.version} aria-describedby={fields.version ? 'version-error' : undefined} disabled={saving} />
          <FieldError id="version-error" message={fields.version} />
        </section>
        <section className="panel form-panel gate-binding">
          <h2>Política de qualidade</h2>
          {policy.state.status === 'loading' && <Loading />}
          {policy.state.status === 'error' && <ErrorNotice retry={policy.retry}>Não foi possível carregar a política.</ErrorNotice>}
          {policy.state.status === 'ready' && <>
            <PolicySummary policy={policy.state.data.data} />
            {baseline && <strong>Referência · {baseline.version} · {baseline.id.slice(0, 8)}</strong>}
            <div className="actions">
              {baseline && !policy.state.data.data.requireBaseline && <button type="button" className="text-button" disabled={saving}
                onClick={() => { setBaseline(undefined); writeKey.reset() }}>Limpar referência</button>}
              <button type="button" disabled={saving} className="button secondary" onClick={() => setChoosing(true)}>
                {baseline ? 'Trocar referência' : 'Escolher referência'}
              </button>
            </div>
          </>}
        </section>
        {choosing && <RunPicker title="Rodada de referência" closedOnly excluded="" selected={baseline?.id}
          onClose={() => setChoosing(false)} onSelect={(id, version) => {
            setBaseline({ id, version })
            writeKey.reset()
            setChoosing(false)
          }} />}
        <fieldset className="panel form-panel selection" disabled={saving} aria-describedby={fields.caseIds ? 'selection-error' : undefined}>
          <legend className="sr-only">Casos de teste</legend>
          <div className="section-heading">
            <h2><ClipboardList size={19} aria-hidden="true" />Casos de teste</h2>
            <span className="badge accent" aria-live="polite">{selection.length} {selection.length === 1 ? 'selecionado' : 'selecionados'}</span>
          </div>
          <FieldError id="selection-error" message={fields.caseIds} />
          {selection.length > 0 && (
            <details className="selection-review">
              <summary>Revisar seleção</summary>
              <ol aria-label="Ordem dos casos selecionados">
                {selection.map((testCase, index) => (
                  <li key={testCase.id}>
                    <span>{index + 1}. {testCase.title}</span>
                    <button type="button" className="tool-button" aria-label={'Remover da seleção ' + testCase.title}
                      onClick={() => toggle(testCase)}><X size={16} aria-hidden="true" /></button>
                  </li>
                ))}
              </ol>
            </details>
          )}
          <SearchField label="Buscar título ou automação" value={searchText} onChange={(value) => {
            setSearchText(value)
            setPage(0)
          }} />
          {selection.length === 50 && <p className="muted">Limite de 50 casos selecionados.</p>}
          {state.status === 'loading' && <Loading />}
          {state.status === 'error' && <ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar os casos.')}</ErrorNotice>}
          {state.status === 'ready' && (
            <>
              {state.data.items.length === 0 ? (
                <Empty title={query ? 'Nenhum caso encontrado' : 'Nenhum caso ativo nesta página'}>
                  {!query && state.data.page === 0 && <Link to="/test-cases/new">Cadastrar um caso</Link>}
                </Empty>
              ) : (
                <ul className="select-list">
                  {state.data.items.map((testCase) => {
                    const checked = selection.some(({ id }) => id === testCase.id)
                    return (
                      <li key={testCase.id}>
                        <label className="check-option">
                          <input type="checkbox" checked={checked} onChange={() => toggle(testCase)}
                            disabled={!checked && selection.length >= 50} />
                          <span><strong>{testCase.title}</strong><small>
                            {testCase.steps.length} {testCase.steps.length === 1 ? 'passo' : 'passos'}
                            {testCase.automationRef && ' · ' + testCase.automationRef.className + '.' + testCase.automationRef.testName}
                          </small></span>
                        </label>
                      </li>
                    )
                  })}
                </ul>
              )}
              <Pagination page={state.data.page} totalPages={state.data.totalPages} onChange={setPage} />
            </>
          )}
        </fieldset>
        <div className="actions">
          <Link to="/runs" className="button secondary">Cancelar</Link>
          <button type="submit" className="button primary" disabled={saving || policy.state.status !== 'ready'}>
            {saving ? 'Abrindo…' : 'Abrir rodada'}<ArrowRight size={17} aria-hidden="true" />
          </button>
        </div>
      </form>
    </>
  )
}
