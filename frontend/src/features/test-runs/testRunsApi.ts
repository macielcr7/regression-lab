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
}
export type TestRun = RunOverview & { items: TestRunItem[] }

const path = '/test-runs'

export const testRunsApi = {
  list: (status: RunStatus | undefined, page: number, signal?: AbortSignal) =>
    api<Page<RunOverview>>(path + pageQuery(status, page), { signal }),
  get: (runId: string, signal?: AbortSignal) => api<TestRun>(path + '/' + runId, { signal }),
  open: (version: string, caseIds: string[]) =>
    api<TestRun>(path, { method: 'POST', body: JSON.stringify({ version, caseIds }) }),
  record: (runId: string, itemId: string, status: ResultStatus, note: string | null) =>
    api<TestRun>(path + '/' + runId + '/items/' + itemId + '/result', {
      method: 'PUT', body: JSON.stringify({ status, note }),
    }),
  close: (runId: string) => api<TestRun>(path + '/' + runId + '/close', { method: 'POST' }),
}
