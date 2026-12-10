import { Archive, ArrowDown, ArrowUp, Plus, Trash2 } from 'lucide-react'
import { useCallback, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { ApiError, getErrorMessage } from '../../shared/api'
import { BackLink, ConfirmDialog, ErrorNotice, FieldError, Loading, PageHeading } from '../../shared/components'
import { formatDate, isRequiredText } from '../../shared/format'
import { useResource } from '../../shared/useResource'
import { testCasesApi } from './testCasesApi'
import type { TestCase } from './testCasesApi'

export function CaseFormPage() {
  const { caseId } = useParams()
  const { state } = useLocation() as { state: { backTo?: string } | null }
  const backTo = state?.backTo ?? '/test-cases'
  const back = <BackLink to={backTo}>Casos de teste</BackLink>

  return (
    <>
      {back}
      {caseId ? <EditCase caseId={caseId} backTo={backTo} /> : <CaseForm backTo={backTo} />}
    </>
  )
}

function EditCase({ caseId, backTo }: { caseId: string; backTo: string }) {
  const load = useCallback((signal: AbortSignal) => testCasesApi.get(caseId, signal), [caseId])
  const { state, retry } = useResource(load)
  if (state.status === 'loading') return <Loading />
  if (state.status === 'error') {
    return <ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar o caso.')}</ErrorNotice>
  }

  const testCase = state.data
  if (testCase.status === 'ACTIVE') return <CaseForm existing={testCase} backTo={backTo} />

  return (
    <>
      <PageHeading title={testCase.title} description={'Arquivado em ' + formatDate(testCase.updatedAt)} />
      <section className="panel form-panel readonly-case">
        <span className="badge neutral"><Archive size={14} aria-hidden="true" />Arquivado</span>
        <h2>Passos</h2>
        <ol className="steps-view">{testCase.steps.map((step, index) => <li key={index}>{step}</li>)}</ol>
        <div className="expected"><h2>Resultado esperado</h2><p>{testCase.expectedResult}</p></div>
      </section>
    </>
  )
}

type Step = { id: number; text: string }

function CaseForm({ existing, backTo }: { existing?: TestCase; backTo: string }) {
  const navigate = useNavigate()
  const [title, setTitle] = useState(existing?.title ?? '')
  const [steps, setSteps] = useState<Step[]>(() => (existing?.steps ?? ['']).map((text, id) => ({ id, text })))
  const [expectedResult, setExpectedResult] = useState(existing?.expectedResult ?? '')
  const nextId = useRef(steps.length)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [notice, setNotice] = useState<string>()
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)

  function setStep(id: number, text: string) {
    setSteps((current) => current.map((step) => step.id === id ? { id, text } : step))
  }

  function moveStep(index: number, offset: number) {
    setSteps((current) => {
      const next = [...current]
      const [step] = next.splice(index, 1)
      next.splice(index + offset, 0, step)
      return next
    })
    setErrors({})
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    const next: Record<string, string> = {}
    if (!isRequiredText(title, 120)) next.title = 'Informe um título de até 120 caracteres.'
    if (!isRequiredText(expectedResult, 1000)) next.expectedResult = 'Informe um resultado esperado de até 1.000 caracteres.'
    steps.forEach(({ id, text }) => {
      if (!isRequiredText(text, 500)) next['step-' + id] = 'Informe um passo de até 500 caracteres.'
    })
    setErrors(next)
    setNotice(undefined)
    if (Object.keys(next).length > 0) return

    setBusy(true)
    const content = { title, steps: steps.map((step) => step.text), expectedResult }
    try {
      if (existing) await testCasesApi.update(existing.id, content)
      else await testCasesApi.create(content)
      navigate(backTo)
    } catch (error) {
      setNotice(getErrorMessage(error, 'Não foi possível salvar o caso.'))
    } finally {
      setBusy(false)
    }
  }

  async function archive() {
    setConfirming(false)
    if (!existing || busy) return
    setBusy(true)
    setNotice(undefined)
    try {
      await testCasesApi.archive(existing.id)
      navigate('/test-cases?status=ARCHIVED')
    } catch (error) {
      const message = getErrorMessage(error, 'Não foi possível arquivar o caso.')
      setNotice(error instanceof ApiError ? message : 'Confira o catálogo antes de tentar arquivar novamente.')
    } finally {
      setBusy(false)
    }
  }

  return (
    <>
      <PageHeading title={existing ? 'Editar caso de teste' : 'Novo caso de teste'}
        action={existing && <button type="button" className="button secondary" disabled={busy} onClick={() => setConfirming(true)}>
          <Archive size={17} aria-hidden="true" />Arquivar caso
        </button>} />
      <form noValidate onSubmit={submit} className="form-layout">
        {notice && <ErrorNotice>{notice}</ErrorNotice>}
        <section className="panel form-panel">
          <label htmlFor="case-title">Título</label>
          <input id="case-title" value={title} onChange={(event) => setTitle(event.target.value)}
            aria-required aria-invalid={!!errors.title} aria-describedby={errors.title ? 'case-title-error' : undefined} disabled={busy} />
          <FieldError id="case-title-error" message={errors.title} />
        </section>

        <fieldset className="panel form-panel">
          <legend className="sr-only">Passos</legend>
          <div className="section-heading">
            <h2>Passos</h2>
            <button type="button" className="button secondary" disabled={busy || steps.length >= 20} onClick={() => {
              const id = nextId.current++
              setSteps((current) => [...current, { id, text: '' }])
            }}><Plus size={16} aria-hidden="true" />Adicionar passo</button>
          </div>
          <ol className="step-editor">
            {steps.map(({ id, text }, index) => (
              <li key={id}>
                <div className="step-input">
                  <label htmlFor={'step-' + id}>Passo {index + 1}</label>
                  <textarea id={'step-' + id} rows={2} value={text} onChange={(event) => setStep(id, event.target.value)}
                    aria-required aria-invalid={!!errors['step-' + id]}
                    aria-describedby={errors['step-' + id] ? 'step-error-' + id : undefined} disabled={busy} />
                  <FieldError id={'step-error-' + id} message={errors['step-' + id]} />
                </div>
                <div className="step-actions">
                  <button className="button secondary icon-button" type="button" aria-label={'Subir passo ' + (index + 1)}
                    disabled={busy || index === 0} onClick={() => moveStep(index, -1)}><ArrowUp size={16} aria-hidden="true" /></button>
                  <button className="button secondary icon-button" type="button" aria-label={'Descer passo ' + (index + 1)}
                    disabled={busy || index === steps.length - 1} onClick={() => moveStep(index, 1)}><ArrowDown size={16} aria-hidden="true" /></button>
                  <button className="button secondary icon-button" type="button" aria-label={'Remover passo ' + (index + 1)}
                    disabled={busy || steps.length === 1} onClick={() => setSteps((current) => current.filter((step) => step.id !== id))}>
                    <Trash2 size={16} aria-hidden="true" />
                  </button>
                </div>
              </li>
            ))}
          </ol>
        </fieldset>

        <section className="panel form-panel">
          <label htmlFor="case-expected">Resultado esperado</label>
          <textarea id="case-expected" rows={4} value={expectedResult} onChange={(event) => setExpectedResult(event.target.value)}
            aria-required aria-invalid={!!errors.expectedResult}
            aria-describedby={errors.expectedResult ? 'case-expected-error' : undefined} disabled={busy} />
          <FieldError id="case-expected-error" message={errors.expectedResult} />
        </section>

        <div className="actions">
          <Link to={backTo} className="button secondary">Cancelar</Link>
          <button type="submit" className="button primary" disabled={busy}>{busy ? 'Salvando…' : 'Salvar caso'}</button>
        </div>
      </form>
      {confirming && <ConfirmDialog title="Arquivar este caso?" confirmLabel="Confirmar arquivamento"
        onCancel={() => setConfirming(false)} onConfirm={archive}>
        O caso sai da seleção de novas rodadas e continua disponível nas rodadas anteriores.
      </ConfirmDialog>}
    </>
  )
}
