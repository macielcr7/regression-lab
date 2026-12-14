import type { Decision } from '../quality-gates/qualityApi'
import { api, pageQuery } from '../../shared/api'
import type { Page } from '../../shared/api'
import type { CaseContent } from '../test-cases/testCasesApi'

export type RunStatus = 'OPEN' | 'CLOSED'
export type ResultStatus = 'PASSED' | 'FAILED' | 'BLOCKED'
export type ItemStatus = 'PENDING' | ResultStatus
export type RunSummary = { total: number; pending: number; passed: number; failed: number; blocked: number }
export type RunOverview = {
  id: string
  version: string
  qualityGateDecision: Decision
  status: RunStatus
  openedAt: string
  closedAt: string | null
  summary: RunSummary
}
export type TestRunItem = CaseContent & {
  id: string
  caseId: string
  position: number
  status: ItemStatus
  note: string | null
  recordedAt: string | null
  attemptCount: number
  resultEtag: string
}
export type TestRun = RunOverview & { items: TestRunItem[] }
export type ResultInput = { status: ResultStatus; note: string | null; defectUrl: string | null }
export type TestRunAttempt = ResultInput & {
  id: string
  number: number
  recordedAt: string
  origin: 'MIGRATED' | 'RECORDED' | 'IMPORTED'
  importId?: string
  buildUrl?: string
}

const path = '/test-runs'

export const testRunsApi = {
  list: (status: RunStatus | undefined, page: number, signal?: AbortSignal, search?: string, size?: number) =>
    api<Page<RunOverview>>(path + pageQuery(status, page, search, size), { signal }),
  get: (runId: string, signal?: AbortSignal) => api<TestRun>(path + '/' + runId, { signal }),
  open: (version: string, caseIds: string[], key: string, gateBaselineId?: string) =>
    api<TestRun>(path, { method: 'POST', headers: { 'Idempotency-Key': key }, body: JSON.stringify({ version, caseIds, gateBaselineId }) }),
  record: (runId: string, itemId: string, content: ResultInput, etag: string, key: string) =>
    api<TestRun>(path + '/' + runId + '/items/' + itemId + '/result', {
      method: 'PUT', headers: { 'If-Match': etag, 'Idempotency-Key': key }, body: JSON.stringify(content),
    }),
  attempts: (runId: string, itemId: string, page: number, signal?: AbortSignal) =>
    api<Page<TestRunAttempt>>(path + '/' + runId + '/items/' + itemId + '/attempts' + pageQuery(undefined, page), { signal }),
  close: (runId: string) => api<TestRun>(path + '/' + runId + '/close', { method: 'POST' }),
}
