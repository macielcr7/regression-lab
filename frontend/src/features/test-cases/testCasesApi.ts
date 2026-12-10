import { api, pageQuery } from '../../shared/api'
import type { Page } from '../../shared/api'

export type CaseStatus = 'ACTIVE' | 'ARCHIVED'
export type CaseContent = { title: string; steps: string[]; expectedResult: string }
export type TestCase = CaseContent & { id: string; status: CaseStatus; createdAt: string; updatedAt: string }

const path = '/test-cases'

export const testCasesApi = {
  list: (status: CaseStatus, page: number, signal?: AbortSignal) =>
    api<Page<TestCase>>(path + pageQuery(status, page), { signal }),
  get: (id: string, signal?: AbortSignal) => api<TestCase>(path + '/' + id, { signal }),
  create: (content: CaseContent) => api<TestCase>(path, { method: 'POST', body: JSON.stringify(content) }),
  update: (id: string, content: CaseContent) =>
    api<TestCase>(path + '/' + id, { method: 'PUT', body: JSON.stringify(content) }),
  archive: (id: string) => api<TestCase>(path + '/' + id + '/archive', { method: 'POST' }),
}
