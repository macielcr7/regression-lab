import { useId, useState } from 'react'
import type { FormEvent } from 'react'
import { ApiError, getErrorMessage } from '../../shared/api'
import { ErrorNotice, FieldError } from '../../shared/components'
import { textLength } from '../../shared/format'
import type { ResultStatus, TestRunItem } from './testRunsApi'

export function RecordTestResultForm({ item, onSave, onCancel, onClosed, onBusy }: {
  item: TestRunItem
  onSave: (status: ResultStatus, note: string | null) => Promise<void>
  onCancel: () => void
  onClosed: (message: string) => void
  onBusy: (busy: boolean) => void
}) {
  const scope = useId()
  const [result, setResult] = useState<ResultStatus | ''>(item.status === 'PENDING' ? '' : item.status)
  const [note, setNote] = useState(item.note ?? '')
  const [fields, setFields] = useState<{ result?: string; note?: string }>({})
  const [notice, setNotice] = useState<string>()
  const [saving, setSaving] = useState(false)
  const noteRequired = result === 'FAILED' || result === 'BLOCKED'

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (saving) return
    let noteError: string | undefined
    if (textLength(note) > 1000) noteError = 'Use até 1.000 caracteres.'
    else if (noteRequired && !note.trim()) noteError = 'Preencha a observação para este resultado.'
    const resultError = result ? undefined : 'Selecione um resultado.'
    setFields({ result: resultError, note: noteError })
    setNotice(undefined)
    if (!result || noteError) return

    setSaving(true)
    onBusy(true)
    try {
      await onSave(result, note || null)
    } catch (error) {
      const message = getErrorMessage(error, 'Não foi possível gravar o resultado.')
      if (error instanceof ApiError && error.problem.code === 'TEST_RUN_CLOSED') onClosed(message)
      else if (error instanceof ApiError && error.problem.code === 'RESULT_NOTE_REQUIRED') setFields({ note: message })
      else setNotice(message)
    } finally {
      setSaving(false)
      onBusy(false)
    }
  }

  return (
    <form noValidate className="result-form" onSubmit={submit} aria-label={'Resultado de ' + item.title}>
      {notice && <ErrorNotice>{notice}</ErrorNotice>}
      <label htmlFor={scope + 'status'}>Resultado</label>
      <select id={scope + 'status'} value={result} onChange={(event) => {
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
        onChange={(event) => { setNote(event.target.value); setFields((current) => ({ ...current, note: undefined })) }} />
      <FieldError id={scope + 'note-error'} message={fields.note} />
      <div className="actions">
        <button type="button" className="button secondary" disabled={saving} onClick={onCancel}>Cancelar</button>
        <button type="submit" className="button primary" disabled={saving}>{saving ? 'Salvando…' : 'Salvar resultado'}</button>
      </div>
    </form>
  )
}
