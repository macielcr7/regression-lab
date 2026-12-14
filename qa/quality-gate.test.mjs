import { test } from 'node:test'
import assert from 'node:assert/strict'
import { exitFor } from '../ops/quality-gate.mjs'

const id = '33333333-3333-4333-8333-333333333333'
const report = {
  runId: id, phase: 'FINAL', decision: 'PASSED', evaluatedAt: '2026-01-15T13:00:00Z',
  summary: { passed: 19, failed: 1, total: 20, pending: 0, blocked: 0 },
  policy: { revision: 1, minPassPercent: 95, maxBlocked: 0, maxRegressions: 0, requireBaseline: false },
  comparableCount: 20, regressionCaseIds: [], baselineId: '55555555-5555-4555-8555-555555555555', activeImports: 0,
  rules: ['PENDING_ITEMS', 'ACTIVE_IMPORTS', 'PASS_RATE', 'BLOCKED', 'REGRESSIONS'].map(code => ({
    code, observed: code === 'PASS_RATE' ? 95 : 0, limit: code === 'PASS_RATE' ? 95 : 0, status: 'PASSED', reason: null,
  })),
}
test('somente aprovação final íntegra da rodada solicitada libera o cliente', () => {
  assert.equal(exitFor(report, id), 0)
  for (const change of [{ phase: 'LEGACY' }, { phase: 'PREVIEW' }, { decision: 'FAILED' }, { rules: [] },
    { runId: 'other' }, { activeImports: 1 }, { policy: null }, { evaluatedAt: null }]) {
    assert.equal(exitFor({ ...report, ...change }, id), 2)
  }
})

test('uma regressão confirmada produz saída de negócio', () => {
  const failed = structuredClone(report)
  failed.decision = 'FAILED'
  failed.regressionCaseIds.push('22222222-2222-4222-8222-222222222222')
  Object.assign(failed.rules.at(-1), { observed: 1, status: 'FAILED', reason: 'ABOVE_LIMIT' })
  assert.equal(exitFor(failed, id), 1)
})
