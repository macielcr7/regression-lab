import { FileCheck2, UploadCloud } from 'lucide-react'
import { useCallback, useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { ApiError, fieldValidationMessage, getErrorMessage } from '../../shared/api'
import { BackLink, ErrorNotice, FieldError, Loading, PageHeading } from '../../shared/components'
import { isDefectUrl } from '../../shared/format'
import { useResource } from '../../shared/useResource'
import { useWriteKey } from '../../shared/useWriteKey'
import { testRunsApi } from '../test-runs/testRunsApi'
import { importsApi, importUrl } from './importsApi'

export function ImportFormPage() {
  const { runId = '' } = useParams()
  const load = useCallback((signal: AbortSignal) => testRunsApi.get(runId, signal), [runId])
  const { state, retry } = useResource(load, { preserveDraft: true })
  const back = <BackLink to={'/runs/' + runId}>Rodada</BackLink>
  if (state.status === 'loading') return <>{back}<Loading /></>
  if (state.status === 'error') return <>{back}<ErrorNotice retry={retry}>{getErrorMessage(state.error, 'Não foi possível carregar a rodada.')}</ErrorNotice></>
  if (state.data.status === 'CLOSED') return <>{back}<PageHeading title="Importar resultados" />
    <ErrorNotice>Esta rodada está encerrada. As importações anteriores continuam disponíveis para consulta.</ErrorNotice></>
  return <>{back}<UploadForm runId={runId} version={state.data.version} /></>
}

function UploadForm({ runId, version }: { runId: string; version: string }) {
  const navigate = useNavigate()
  const [file, setFile] = useState<File | null>(null)
  const [buildUrl, setBuildUrl] = useState('')
  const [errors, setErrors] = useState<{ file?: string; buildUrl?: string }>({})
  const [notice, setNotice] = useState<string>()
  const [busy, setBusy] = useState(false)
  const fileInput = useRef<HTMLInputElement>(null)
  const urlInput = useRef<HTMLInputElement>(null)
  const pendingFocus = useRef<'file' | 'url' | null>(null)
  const writeKey = useWriteKey()

  useEffect(() => {
    if (!busy && pendingFocus.current) {
      (pendingFocus.current === 'file' ? fileInput : urlInput).current?.focus()
      pendingFocus.current = null
    }
  }, [busy, errors])

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (busy) return
    const fileError = !file ? 'Selecione um arquivo JUnit XML.' : file.size === 0
      ? 'O arquivo selecionado está vazio.' : file.size > 5 * 1024 * 1024
      ? 'O arquivo deve ter no máximo 5 MiB.' : undefined
    const urlError = buildUrl && !isDefectUrl(buildUrl) ? 'Informe um endereço HTTP ou HTTPS válido.' : undefined
    setErrors({ file: fileError, buildUrl: urlError })
    setNotice(undefined)
    if (fileError || urlError || !file) {
      if (fileError) fileInput.current?.focus()
      else urlInput.current?.focus()
      return
    }
    setBusy(true)
    try {
      const result = await importsApi.submit(runId, file, buildUrl, writeKey.get())
      navigate(importUrl(runId, result.id))
    } catch (error) {
      const uploadError = error instanceof ApiError && error.status === 413
        ? 'O arquivo deve ter no máximo 5 MiB.' : fieldValidationMessage(error, 'file')
      const buildError = fieldValidationMessage(error, 'buildUrl')
      setErrors({ file: uploadError, buildUrl: buildError })
      if (uploadError) pendingFocus.current = 'file'
      else if (buildError) pendingFocus.current = 'url'
      else setNotice(getErrorMessage(error, 'Não foi possível confirmar o envio. Você pode reenviar os mesmos dados.'))
    } finally {
      setBusy(false)
    }
  }

  return <>
    <PageHeading title="Importar resultados" description={'Rodada ' + version} />
    <form className="form-layout" noValidate onSubmit={submit}>
      {notice && <ErrorNotice>{notice}</ErrorNotice>}
      <section className="panel form-panel">
        <label htmlFor="import-file">Arquivo JUnit XML</label>
        <div className="file-drop">
          <input ref={fileInput} id="import-file" type="file" accept=".xml,application/xml,text/xml" disabled={busy} autoFocus
            aria-required aria-invalid={!!errors.file} aria-describedby={'import-file-hint' + (errors.file ? ' import-file-error' : '')}
            onChange={(event) => {
              writeKey.reset()
              setFile(event.target.files?.[0] ?? null)
              setErrors((current) => ({ ...current, file: undefined }))
              setNotice(undefined)
            }} />
          {file ? <FileCheck2 size={28} aria-hidden="true" /> : <UploadCloud size={28} aria-hidden="true" />}
          <strong>{file ? file.name : 'Selecione ou arraste um arquivo aqui'}</strong>
          <span id="import-file-hint" className="muted">
            {file ? Math.ceil(file.size / 1024) + ' KiB · Clique para trocar o arquivo' : 'JUnit XML de até 5 MiB'}
          </span>
        </div>
        <FieldError id="import-file-error" message={errors.file} />
        <label htmlFor="import-build">Link do build <span className="muted">(opcional)</span></label>
        <input ref={urlInput} id="import-build" type="url" value={buildUrl} disabled={busy} placeholder="https://example.com/builds/42"
          aria-invalid={!!errors.buildUrl} aria-describedby={errors.buildUrl ? 'import-build-error' : undefined}
          onChange={(event) => { writeKey.reset(); setBuildUrl(event.target.value); setErrors((current) => ({ ...current, buildUrl: undefined })); setNotice(undefined) }} />
        <FieldError id="import-build-error" message={errors.buildUrl} />
      </section>
      <div className="actions">
        <Link className="button secondary" to={'/runs/' + runId}>Cancelar</Link>
        <button className="button primary" disabled={busy} type="submit">{busy ? 'Enviando…' : 'Importar resultados'}</button>
      </div>
    </form>
  </>
}
