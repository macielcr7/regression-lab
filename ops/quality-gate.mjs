// Usage: node ops/quality-gate.mjs <run-id>. Supply credentials through the environment.
import { pathToFileURL } from 'node:url'

const codes = ['PENDING_ITEMS', 'ACTIVE_IMPORTS', 'BLOCKED', 'PASS_RATE', 'REGRESSIONS']
const count = value => Number.isSafeInteger(value) && value >= 0

export function exitFor(report, id) {
  if (!report || report.runId !== id || report.phase !== 'FINAL' || !Number.isFinite(Date.parse(report.evaluatedAt))) return 2
  const { policy, summary, activeImports, rules, regressionCaseIds } = report
  if (!policy || !count(policy.revision) || !policy.revision || !summary || !count(activeImports)
      || !Array.isArray(regressionCaseIds) || !Array.isArray(rules) || rules.length !== codes.length) return 2
  const { passed, failed, blocked, total, pending } = summary
  if (![passed, failed, blocked, total, pending].every(count) || !total || total > 50
      || passed + failed + blocked + pending !== total || pending !== 0) return 2
  if (!count(policy.minPassPercent) || !policy.minPassPercent || policy.minPassPercent > 100
      || !count(policy.maxBlocked) || !count(policy.maxRegressions) || typeof policy.requireBaseline !== 'boolean') return 2
  const baseline = report.baselineId
  if (baseline === null ? policy.requireBaseline || report.comparableCount !== null || regressionCaseIds.length
    : !baseline || typeof baseline !== 'string' || !count(report.comparableCount) || report.comparableCount > total
      || regressionCaseIds.length > report.comparableCount) return 2
  const expected = [
    [0, 0], [activeImports, 0], [blocked, policy.maxBlocked],
    [passed + failed ? 100 * passed / (passed + failed) : null, policy.minPassPercent],
    [report.comparableCount ? regressionCaseIds.length : null, policy.maxRegressions],
  ]
  let rejected = false
  for (const [index, code] of codes.entries()) {
    const rule = rules.find(r => r?.code === code)
    const [value, limit] = expected[index]
    if (!rule || rule.limit !== limit || rule.observed !== value || !('reason' in rule)) return 2
    const status = code === 'REGRESSIONS' && !baseline ? 'NOT_APPLICABLE'
      : value === null || (code === 'PASS_RATE' ? 100 * passed < limit * (passed + failed) : value > limit)
        ? 'FAILED' : 'PASSED'
    if (rule.status !== status || (status === 'PASSED' ? rule.reason !== null : !rule.reason)) return 2
    if (status === 'FAILED') rejected = true
  }
  if (report.decision !== (rejected ? 'FAILED' : 'PASSED')) return 2
  return rejected ? 1 : 0
}

async function main() {
  const origin = new URL(process.env.RL_API_ORIGIN ?? 'http://127.0.0.1:3000')
  const id = process.argv[2]
  if (!/^[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}$/i.test(id) ||
      !(origin.protocol === 'https:' || (origin.protocol === 'http:' && ['localhost', '127.0.0.1'].includes(origin.hostname)))) return 2
  const headers = process.env.RL_ACCESS_TOKEN ? { Authorization: 'Bearer ' + process.env.RL_ACCESS_TOKEN } : {}
  const response = await fetch(new URL('/api/v1/test-runs/' + id + '/quality-gate', origin),
    { headers, redirect: 'error', signal: AbortSignal.timeout(10000) })
  if (response.status !== 200) {
    console.error('HTTP', response.status, 'request', response.headers.get('X-Request-Id'))
    return 2
  }
  const report = await response.json()
  const code = exitFor(report, id)
  if (code === 2) console.error('Parecer final indisponível ou inconsistente.')
  else console.log(report.decision, ...report.rules.filter(r => r.status === 'FAILED').map(r => r.code))
  return code
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  try { process.exitCode = await main() } catch { console.error('Falha na consulta do parecer.'); process.exitCode = 2 }
}
