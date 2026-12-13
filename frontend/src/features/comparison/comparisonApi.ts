import { api } from '../../shared/api'
import type { ItemStatus, RunOverview } from '../test-runs/testRunsApi'

export type ComparedRun = Pick<RunOverview, 'id' | 'version' | 'status' | 'openedAt'>
export type ComparedItem = {
  itemId: string
  title: string
  status: ItemStatus
  note: string | null
  attemptCount: number
}
export type Change = 'REGRESSION' | 'RECOVERED' | 'STILL_FAILING' | 'STABLE' | 'INCONCLUSIVE' | 'ADDED' | 'REMOVED' | 'MODIFIED'
export type SnapshotField = 'TITLE' | 'STEPS' | 'EXPECTED_RESULT' | 'AUTOMATION_REF'
export type ComparisonEntry = {
  caseId: string
  change: Change
  changedFields: SnapshotField[]
  baseline: ComparedItem | null
  current: ComparedItem | null
}
export type Comparison = { baseline: ComparedRun; current: ComparedRun; entries: ComparisonEntry[] }

export function compareUrl(baseline: string, current: string) {
  return '/compare?' + new URLSearchParams({ baseline, current })
}

export function compareRuns(baseline: string, current: string, signal: AbortSignal) {
  const query = new URLSearchParams({ baselineId: baseline })
  return api<Comparison>('/test-runs/' + encodeURIComponent(current) + '/comparison?' + query, { signal })
}
