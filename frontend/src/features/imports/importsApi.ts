import { api } from '../../shared/api'
import type { Page } from '../../shared/api'

export type ImportStatus = 'QUEUED' | 'PROCESSING' | 'RETRY_SCHEDULED' | 'COMPLETED' | 'REJECTED' | 'FAILED'
export type Disposition = 'APPLIED' | 'SKIPPED' | 'INVALID_IDENTITY' | 'AMBIGUOUS' | 'UNMATCHED' | 'CONFLICT'
export type ImportTotals = {
  total: number; applied: number; skipped: number; invalidIdentity: number; ambiguous: number; unmatched: number; conflicts: number
}
export type TestRunImport = {
  id: string; runId: string; fileName: string; buildUrl: string | null; status: ImportStatus
  processingAttempts: number; submittedAt: string; updatedAt: string; nextRetryAt: string | null
  finishedAt: string | null; totals: ImportTotals | null; error: { code: string; detail: string } | null
}
export type ImportEntry = {
  position: number; className: string | null; testName: string | null
  sourceStatus: 'PASSED' | 'FAILED' | 'SKIPPED'; disposition: Disposition
  itemId: string | null; attemptId: string | null
}

export const statusLabels: Record<ImportStatus, string> = {
  QUEUED: 'Aguardando processamento', PROCESSING: 'Processando', RETRY_SCHEDULED: 'Nova tentativa agendada',
  COMPLETED: 'Concluída', REJECTED: 'Rejeitada', FAILED: 'Falhou',
}
export const dispositionLabels: Record<Disposition, string> = {
  APPLIED: 'Aplicado', SKIPPED: 'Ignorado', INVALID_IDENTITY: 'Identificação inválida',
  AMBIGUOUS: 'Ambíguo', UNMATCHED: 'Sem vínculo', CONFLICT: 'Conflito',
}
export const importPath = (runId: string, importId?: string) =>
  '/test-runs/' + runId + '/imports' + (importId ? '/' + importId : '')

export const importsApi = {
  list: (runId: string, page: number, signal?: AbortSignal) =>
    api<Page<TestRunImport>>(importPath(runId) + '?page=' + page, { signal }),
  get: (runId: string, importId: string, signal?: AbortSignal) =>
    api<TestRunImport>(importPath(runId, importId), { signal }),
  submit: (runId: string, file: File, buildUrl: string, key: string) => {
    const body = new FormData()
    body.append('file', file)
    if (buildUrl) body.append('buildUrl', buildUrl)
    return api<TestRunImport>(importPath(runId), { method: 'POST', headers: { 'Idempotency-Key': key }, body })
  },
  entries: (runId: string, importId: string, page: number, disposition: Disposition | '', signal?: AbortSignal) => {
    const query = new URLSearchParams({ page: String(page) })
    if (disposition) query.set('disposition', disposition)
    return api<Page<ImportEntry>>(importPath(runId, importId) + '/entries?' + query, { signal })
  },
}

export function importUrl(runId: string, importId: string) {
  return '/runs/' + runId + '/imports/' + importId
}
