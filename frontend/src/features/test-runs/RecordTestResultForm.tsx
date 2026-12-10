import { useId, useState } from 'react'
import type { FormEvent } from 'react'
import { ApiError, fieldValidationMessage, getErrorMessage } from '../../shared/api'
import { ErrorNotice, FieldError } from '../../shared/components'
import { isAllowedText, isDefectUrl, trimmedText } from '../../shared/format'
import { useWriteKey } from '../../shared/useWriteKey'
import { ResultBadge } from './RunIndicators'
import type { ResultInput, ResultStatus, TestRunItem } from './testRunsApi'

type CurrentItem = { item: TestRunItem; closed: boolean }

export function RecordTestResultForm({ item, onSave, onConsult, onCancel, onClosed, onBusy }: {
  item: TestRunItem
  onSave: (input: ResultInput, revision: string, key: string) => Promise<void>
  onConsult: () => Promise<CurrentItem>
  onCancel: () => void
  onClosed: (message: string) => void
  onBusy: (busy: boolean) => void
}) {
  const scope = useId()
  const [result, setResult] = useState<ResultStatus | ''>(item.status === 'PENDING' ? '' : item.status)
  const [note, setNote] = useState(item.note ?? '')
  const [defectUrl, setDefectUrl] = useState('')
  const [fields, setFields] = useState<{ result?: string; note?: string; defectUrl?: string }>({})
  const [notice, setNotice] = useState<string>()
  const [saving, setSaving] = useState(false)
  const [consulting, setConsulting] = useState(false)
  const [conflict, setConflict] = useState(false)
  const [latest, setLatest] = useState<CurrentItem>()
  const writeKey = useWriteKey()
  const noteRequired = result === 'FAILED' || result === 'BLOCKED'

  async function save(revision = item.resultEtag) {
    if (saving || consulting) return
    let noteError: string | undefined
    if (!isAllowedText(note, 1000)) noteError = 'Use até 1.000 caracteres válidos.'
    else if (noteRequired && !trimmedText(note)) noteError = 'Preencha a observação para este resultado.'
    const resultError = result ? undefined : 'Selecione um resultado.'
    const urlError = defectUrl && !isDefectUrl(defectUrl) ? 'Informe um endereço HTTP ou HTTPS válido.' : undefined
    setFields({ result: resultError, note: noteError, defectUrl: urlError })
    setNotice(undefined)
    if (!result || noteError || urlError) return

    setSaving(true)
    onBusy(true)
    try {
      await onSave({ status: result, note: note || null, defectUrl: defectUrl || null }, revision, writeKey.get(revision))
    } catch (error) {
      const message = getErrorMessage(error, 'Não foi possível confirmar o resultado. Você pode reenviar os mesmos dados.')
      if (error instanceof ApiError && error.status === 412) {
        setConflict(true)
        setLatest(undefined)
      } else if (error instanceof ApiError && error.problem.code === 'TEST_RUN_CLOSED') onClosed(message)
      else if (error instanceof ApiError && error.problem.code === 'RESULT_NOTE_REQUIRED') setFields({ note: message })
      else {
        const resultError = fieldValidationMessage(error, 'status')
        const noteError = fieldValidationMessage(error, 'note')
        const defectError = fieldValidationMessage(error, 'defectUrl')
        setFields({ result: resultError, note: noteError, defectUrl: defectError })
        if (!resultError && !noteError && !defectError) setNotice(message)
      }
    } finally {
      setSaving(false)
      onBusy(false)
    }
  }

  async function consultCurrent() {
    if (consulting) return
    setConsulting(true)
    setNotice(undefined)
    try {
      setLatest(await onConsult())
    } catch (error) {
      setNotice(getErrorMessage(error, 'Não foi possível consultar o resultado atual.'))
    } finally {
      setConsulting(false)
    }
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!conflict) void save()
  }

  return (
    <form noValidate className="result-form" onSubmit={submit} aria-label={'Resultado de ' + item.title}>
      {notice && <ErrorNotice>{notice}</ErrorNotice>}
      {conflict && <section className="conflict-review" aria-label="Revisão do resultado">
        <ErrorNotice>Outra tentativa foi registrada. Consulte o resultado atual antes de salvar seu rascunho.</ErrorNotice>
        {!latest && <button type="button" className="button secondary" disabled={consulting} onClick={consultCurrent}>
          Consultar resultado atual
        </button>}
        {latest && <>
          <h3>Resultado atual</h3>
          <ResultBadge status={latest.item.status} />
          {latest.item.note && <p className="preserve-text">{latest.item.note}</p>}
          {latest.closed ? <p>Esta rodada está encerrada.</p> :
            <button type="button" className="button secondary" disabled={saving} onClick={() => void save(latest.item.resultEtag)}>
              Confirmar nova tentativa
            </button>}
        </>}
      </section>}
      <label htmlFor={scope + 'status'}>Resultado</label>
      <select id={scope + 'status'} value={result} onChange={(event) => {
        writeKey.reset()
        setResult(event.target.value as ResultStatus | '')
        setFields({})
      }} autoFocus disabled={saving} aria-required aria-invalid={!!fields.result}
        aria-describedby={fields.result ? scope + 'status-error' : undefined}>
        <option value="">Selecione</option>
        <option value="PASSED">Aprovado</option>
        <option value="FAILED">Reprovado</option>
        <option value="BLOCKED">Bloqueado</option>
      </select>
      <FieldError id={scope + 'status-error'} message={fields.result} />
      <label htmlFor={scope + 'note'}>Observação {noteRequired ? <span className="muted">(obrigatória)</span> : <span className="muted">(opcional)</span>}</label>
      <textarea id={scope + 'note'} rows={3} value={note} disabled={saving} aria-required={noteRequired}
        aria-invalid={!!fields.note} aria-describedby={fields.note ? scope + 'note-error' : undefined}
        onChange={(event) => {
          writeKey.reset()
          setNote(event.target.value)
          setFields((current) => ({ ...current, note: undefined }))
        }} />
      <FieldError id={scope + 'note-error'} message={fields.note} />
      <label htmlFor={scope + 'defect'}>Referência de defeito <span className="muted">(opcional)</span></label>
      <input type="url" id={scope + 'defect'} value={defectUrl} disabled={saving}
        aria-invalid={!!fields.defectUrl} aria-describedby={fields.defectUrl ? scope + 'defect-error' : undefined}
        onChange={(event) => {
          writeKey.reset()
          setDefectUrl(event.target.value)
          setFields((current) => ({ ...current, defectUrl: undefined }))
        }} />
      <FieldError id={scope + 'defect-error'} message={fields.defectUrl} />
      <div className="actions">
        <button type="button" className="button secondary" disabled={saving} onClick={onCancel}>Cancelar</button>
        <button type="submit" className="button primary" disabled={saving || conflict}>{saving ? 'Salvando…' : 'Salvar resultado'}</button>
      </div>
    </form>
  )
}
