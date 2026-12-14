import { usePermission } from '../session/access'
import { Archive, ArrowDown, ArrowUp, Plus, Trash2 } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom'
import { ApiError, fieldValidationMessage, getErrorMessage } from '../../shared/api'
import { BackLink, ConfirmDialog, ErrorNotice, FieldError, Loading, PageHeading } from '../../shared/components'
import { formatDate, isRequiredText, trimmedText } from '../../shared/format'
import { useResource } from '../../shared/useResource'
import { useWriteKey } from '../../shared/useWriteKey'
import { testCasesApi } from './testCasesApi'
import type { TestCaseDetail } from './testCasesApi'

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
  const edit = usePermission('EDIT_CATALOG')
  const load = useCallback((signal: AbortSignal) => testCasesApi.get(caseId, signal), [caseId])
  const { state, retry } = useResource(load, { preserveDraft: true })
  if (state.status === 'loading') return <Loading />
  if (state.status === 'error') {
    return <ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar o caso.')}</ErrorNotice>
  }

  const testCase = state.data
  if (edit && testCase.status === 'ACTIVE') return <CaseForm existing={testCase} backTo={backTo} />

  return (
    <>
      <PageHeading title={testCase.title} description={testCase.status === 'ARCHIVED' ? 'Arquivado em ' + formatDate(testCase.updatedAt) : 'Somente leitura'} />
      <section className="panel form-panel readonly-case">
        {testCase.status === 'ARCHIVED' && <span className="badge neutral"><Archive size={14} aria-hidden="true" />Arquivado</span>}
        <h2>Passos</h2>
        <ol className="steps-view">{testCase.steps.map((step, index) => <li key={index}>{step}</li>)}</ol>
        <div className="expected"><h2>Resultado esperado</h2><p>{testCase.expectedResult}</p></div>
        {testCase.automationRef && <div className="automation-reference">
          <h2>Referência da automação</h2>
          <p>Classe: {testCase.automationRef.className}</p>
          <p>Nome do teste: {testCase.automationRef.testName}</p>
        </div>}
      </section>
    </>
  )
}

type Step = { id: number; text: string }

function CaseForm({ existing, backTo }: { existing?: TestCaseDetail; backTo: string }) {
  const navigate = useNavigate()
  const [title, setTitle] = useState(existing?.title ?? '')
  const [steps, setSteps] = useState<Step[]>(() => (existing?.steps ?? ['']).map((text, id) => ({ id, text })))
  const [expectedResult, setExpectedResult] = useState(existing?.expectedResult ?? '')
  const [className, setClassName] = useState(existing?.automationRef?.className ?? '')
  const [testName, setTestName] = useState(existing?.automationRef?.testName ?? '')
  const [automationChanged, setAutomationChanged] = useState(false)
  const nextId = useRef(steps.length)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [notice, setNotice] = useState<string>()
  const [confirming, setConfirming] = useState(false)
  const [busy, setBusy] = useState(false)
  const pendingFocus = useRef<string | null>(null)
  const [conflict, setConflict] = useState<'edit' | 'archive'>()
  const [latest, setLatest] = useState<TestCaseDetail>()
  const writeKey = useWriteKey()

  useEffect(() => {
    if (!busy && pendingFocus.current) {
      document.getElementById(pendingFocus.current)?.focus()
      pendingFocus.current = null
    }
  }, [busy, errors])

  function setStep(id: number, text: string) {
    writeKey.reset()
    setSteps((current) => current.map((step) => step.id === id ? { id, text } : step))
  }

  function moveStep(index: number, offset: number) {
    writeKey.reset()
    setSteps((current) => {
      const next = [...current]
      const [step] = next.splice(index, 1)
      next.splice(index + offset, 0, step)
      return next
    })
    setErrors({})
  }

  async function save(revision = existing?.etag ?? '') {
    if (busy) return
    const next: Record<string, string> = {}
    if (!isRequiredText(title, 120)) next.title = 'Informe um título de até 120 caracteres.'
    if (!isRequiredText(expectedResult, 1000)) next.expectedResult = 'Informe um resultado esperado de até 1.000 caracteres.'
    const hasAutomation = !!trimmedText(className) || !!trimmedText(testName)
    const validReferencePart = (value: string) => isRequiredText(value, 256) && !Array.from(value).some((char) => {
      const point = char.codePointAt(0)!
      return point < 32 || (point >= 127 && point <= 159)
    })
    if (hasAutomation && !validReferencePart(className)) next.className = 'Informe uma classe de até 256 caracteres válidos.'
    if (hasAutomation && !validReferencePart(testName)) next.testName = 'Informe um nome de teste de até 256 caracteres válidos.'
    steps.forEach(({ id, text }) => {
      if (!isRequiredText(text, 500)) next['step-' + id] = 'Informe um passo de até 500 caracteres.'
    })
    setErrors(next)
    setNotice(undefined)
    if (Object.keys(next).length > 0) {
      focusInvalid(next)
      return
    }

    setBusy(true)
    const content = {
      title, steps: steps.map((step) => step.text), expectedResult,
      ...((automationChanged || (!existing && hasAutomation))
        ? { automationRef: hasAutomation ? { className, testName } : null }
        : {}),
    }
    try {
      if (existing) await testCasesApi.update(existing.id, content, revision)
      else await testCasesApi.create(content, writeKey.get())
      navigate(backTo)
    } catch (error) {
      if (showConflict(error, 'edit')) return
      const invalidFields: Record<string, string> = {}
      const comparisons = [['title', 'title'], ['expectedResult', 'expectedResult'],
        ['automationRef.className', 'className'], ['automationRef.testName', 'testName'],
        ...steps.map(({ id }, index) => ['steps[' + index + ']', 'step-' + id])]
      for (const [field, input] of comparisons) {
        const message = fieldValidationMessage(error, field)
        if (message) invalidFields[input] = message
      }
      setErrors(invalidFields)
      if (Object.keys(invalidFields).length) focusInvalid(invalidFields, true)
      if (!Object.keys(invalidFields).length) {
        setNotice(getErrorMessage(error, 'Não foi possível confirmar o salvamento. Você pode reenviar os mesmos dados.'))
      }
    } finally {
      setBusy(false)
    }
  }

  function focusInvalid(fields: Record<string, string>, afterBusy = false) {
    const ordered = [
      ['title', 'case-title'], ...steps.map(({ id }) => ['step-' + id, 'step-' + id]),
      ['expectedResult', 'case-expected'], ['className', 'automation-class'], ['testName', 'automation-test'],
    ]
    const inputId = ordered.find(([field]) => fields[field])?.[1]
    if (inputId && afterBusy) pendingFocus.current = inputId
    else if (inputId) document.getElementById(inputId)?.focus()
  }

  async function archive(revision = existing?.etag ?? '') {
    setConfirming(false)
    if (!existing || busy) return
    setBusy(true)
    setNotice(undefined)
    try {
      await testCasesApi.archive(existing.id, revision)
      navigate('/test-cases?status=ARCHIVED')
    } catch (error) {
      if (showConflict(error, 'archive')) return
      const message = getErrorMessage(error, 'Não foi possível arquivar o caso.')
      setNotice(error instanceof ApiError ? message : 'Confira o catálogo antes de tentar arquivar novamente.')
    } finally {
      setBusy(false)
    }
  }

  function showConflict(error: unknown, action: 'edit' | 'archive') {
    if (!(error instanceof ApiError) || error.status !== 412) return false
    setConflict(action)
    setLatest(undefined)
    return true
  }

  async function consultCurrent() {
    if (!existing || busy) return
    setBusy(true)
    setNotice(undefined)
    try {
      setLatest(await testCasesApi.get(existing.id))
    } catch (error) {
      setNotice(getErrorMessage(error, 'Não foi possível consultar a versão atual.'))
    } finally {
      setBusy(false)
    }
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!conflict) void save()
  }

  return (
    <>
      <PageHeading title={existing ? 'Editar caso de teste' : 'Novo caso de teste'}
        action={existing && <button type="button" className="button secondary" disabled={busy || !!conflict} onClick={() => setConfirming(true)}>
          <Archive size={17} aria-hidden="true" />Arquivar caso
        </button>} />
      <form noValidate onSubmit={submit} className="form-layout">
        {notice && <ErrorNotice>{notice}</ErrorNotice>}
        {conflict && <section className="panel form-panel conflict-review" aria-label="Revisão do caso">
          <ErrorNotice>Outra alteração foi salva. Consulte a versão atual para revisar seu rascunho.</ErrorNotice>
          {!latest && <button type="button" className="button secondary" disabled={busy} onClick={consultCurrent}>
            Consultar versão atual
          </button>}
          {latest && <>
            <h2>Versão atual do caso</h2>
            <p><strong>{latest.title}</strong></p>
            <ol className="steps-view">{latest.steps.map((step, index) => <li key={index}>{step}</li>)}</ol>
            <p>{latest.expectedResult}</p>
            <p><strong>Referência da automação:</strong> {latest.automationRef
              ? latest.automationRef.className + ' / ' + latest.automationRef.testName : 'Nenhuma'}</p>
            {latest.status === 'ARCHIVED' && <p>Este caso está arquivado.</p>}
            <button type="button" className="button secondary"
              disabled={busy || (conflict === 'edit' && latest.status === 'ARCHIVED')}
              onClick={() => { if (conflict === 'edit') void save(latest.etag); else void archive(latest.etag) }}>
              {conflict === 'edit' ? 'Reaplicar alteração' : 'Confirmar arquivamento nesta revisão'}
            </button>
          </>}
        </section>}
        <section className="panel form-panel">
          <label htmlFor="case-title">Título</label>
          <input id="case-title" value={title} onChange={(event) => { writeKey.reset(); setTitle(event.target.value) }}
            aria-required aria-invalid={!!errors.title} aria-describedby={errors.title ? 'case-title-error' : undefined} disabled={busy} />
          <FieldError id="case-title-error" message={errors.title} />
        </section>

        <fieldset className="panel form-panel">
          <legend className="sr-only">Passos</legend>
          <div className="section-heading">
            <h2>Passos</h2>
            <button type="button" className="button secondary" disabled={busy || steps.length >= 20} onClick={() => {
              writeKey.reset()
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
                    disabled={busy || steps.length === 1} onClick={() => {
                      writeKey.reset()
                      setSteps((current) => current.filter((step) => step.id !== id))
                    }}>
                    <Trash2 size={16} aria-hidden="true" />
                  </button>
                </div>
              </li>
            ))}
          </ol>
        </fieldset>

        <section className="panel form-panel">
          <label htmlFor="case-expected">Resultado esperado</label>
          <textarea id="case-expected" rows={4} value={expectedResult}
            onChange={(event) => { writeKey.reset(); setExpectedResult(event.target.value) }}
            aria-required aria-invalid={!!errors.expectedResult}
            aria-describedby={errors.expectedResult ? 'case-expected-error' : undefined} disabled={busy} />
          <FieldError id="case-expected-error" message={errors.expectedResult} />
        </section>

        <fieldset className="panel form-panel">
          <legend className="sr-only">Referência da automação</legend>
          <h2>Referência da automação <span className="muted">(opcional)</span></h2>
          <p className="muted">Preencha os dois campos para associar resultados de automação.</p>
          <label htmlFor="automation-class">Classe</label>
          <input id="automation-class" placeholder="CheckoutTest" value={className} disabled={busy}
            aria-invalid={!!errors.className} aria-describedby={errors.className ? 'automation-class-error' : undefined}
            onChange={(event) => { writeKey.reset(); setAutomationChanged(true); setClassName(event.target.value) }} />
          <FieldError id="automation-class-error" message={errors.className} />
          <label htmlFor="automation-test">Nome do teste</label>
          <input id="automation-test" placeholder="appliesValidCoupon" value={testName} disabled={busy}
            aria-invalid={!!errors.testName} aria-describedby={errors.testName ? 'automation-test-error' : undefined}
            onChange={(event) => { writeKey.reset(); setAutomationChanged(true); setTestName(event.target.value) }} />
          <FieldError id="automation-test-error" message={errors.testName} />
        </fieldset>

        <div className="actions">
          <Link to={backTo} className="button secondary">Cancelar</Link>
          <button type="submit" className="button primary" disabled={busy || !!conflict}>{busy ? 'Salvando…' : 'Salvar caso'}</button>
        </div>
      </form>
      {confirming && <ConfirmDialog title="Arquivar este caso?" confirmLabel="Confirmar arquivamento"
        onCancel={() => setConfirming(false)} onConfirm={() => void archive()}>
        O caso sai da seleção de novas rodadas e continua disponível nas rodadas anteriores.
      </ConfirmDialog>}
    </>
  )
}
