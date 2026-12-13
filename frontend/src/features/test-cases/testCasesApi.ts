import { api, apiResponse, pageQuery } from '../../shared/api'
import type { Page } from '../../shared/api'

export type CaseStatus = 'ACTIVE' | 'ARCHIVED'
export type AutomationReference = { className: string; testName: string }
export type CaseContent = { title: string; steps: string[]; expectedResult: string; automationRef?: AutomationReference | null }
export type TestCase = CaseContent & { id: string; status: CaseStatus; createdAt: string; updatedAt: string }
export type TestCaseDetail = TestCase & { etag: string }

const path = '/test-cases'

async function caseDetail(route: string, options: RequestInit): Promise<TestCaseDetail> {
  const { data, headers } = await apiResponse<TestCase>(route, options)
  const etag = headers.get('ETag')
  if (!etag) throw new Error('O servidor não informou a revisão do caso.')
  return { ...data, etag }
}

export const testCasesApi = {
  list: (status: CaseStatus, page: number, signal?: AbortSignal, search?: string) =>
    api<Page<TestCase>>(path + pageQuery(status, page, search), { signal }),
  get: (id: string, signal?: AbortSignal) => caseDetail(path + '/' + id, { signal }),
  create: (content: CaseContent, key: string) => caseDetail(path, {
    method: 'POST', headers: { 'Idempotency-Key': key }, body: JSON.stringify(content),
  }),
  update: (id: string, content: CaseContent, etag: string) => caseDetail(path + '/' + id, {
    method: 'PUT', headers: { 'If-Match': etag }, body: JSON.stringify(content),
  }),
  archive: (id: string, etag: string) => caseDetail(path + '/' + id + '/archive', {
    method: 'POST', headers: { 'If-Match': etag },
  }),
}
