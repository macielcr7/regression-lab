import { api, apiResponse } from '../../shared/api'
import type { RunSummary } from '../test-runs/testRunsApi'

export type Decision = 'PENDING' | 'NOT_EVALUATED' | 'PASSED' | 'FAILED'
export type Policy = {
  revision: number
  minPassPercent: number
  maxBlocked: number
  maxRegressions: number
  requireBaseline: boolean
}
export type Rule = {
  code: 'PENDING_ITEMS' | 'ACTIVE_IMPORTS' | 'PASS_RATE' | 'BLOCKED' | 'REGRESSIONS'
  status: 'PASSED' | 'FAILED' | 'NOT_APPLICABLE'
  observed: number | null
  limit: number
  reason: 'NO_CONCLUSIVE_RESULTS' | 'NO_BASELINE' | 'NO_COMPARABLE_CASES' | 'BELOW_MINIMUM' | 'ABOVE_LIMIT' | null
}
export type Report = {
  runId: string
  phase: 'PREVIEW' | 'FINAL' | 'LEGACY'
  decision: Decision
  evaluatedAt: string | null
  policy: Policy | null
  baselineId: string | null
  activeImports: number | null
  comparableCount: number | null
  regressionCaseIds: string[]
  rules: Rule[]
  summary: RunSummary
}
const path = '/quality-gate-policy'
export const getPolicy = (signal?: AbortSignal) => apiResponse<Policy>(path, { signal })
export const savePolicy = (policy: Policy, tag: string) => {
  const { minPassPercent, maxBlocked, maxRegressions, requireBaseline } = policy
  return apiResponse<Policy>(path, { method: 'PUT', headers: { 'If-Match': tag },
    body: JSON.stringify({ minPassPercent, maxBlocked, maxRegressions, requireBaseline }) })
}
export const getReport = (runId: string, signal?: AbortSignal) =>
  api<Report>('/test-runs/' + encodeURIComponent(runId) + '/quality-gate', { signal })
