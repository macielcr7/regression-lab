import http from 'k6/http'
import exec from 'k6/execution'
import { check, sleep } from 'k6'
import { Trend, Rate, Counter } from 'k6/metrics'

const base = 'http://web/api/v1'
const tokenEndpoint = 'http://keycloak:8080/realms/lab/protocol/openid-connect/token'
const marker = __ENV.RL_QA_MARK
const phase = __ENV.LAB_PHASE
const full = __ENV.LAB_PROFILE === 'reference'
const measuring = phase === 'measure'
const duration = measuring ? (full ? 300 : 60) : (full ? 60 : 15)
const sample = open('/suite/sample.xml', 'b')
const ids = ['10000000-0000-4000-8000-000000000001', '10000000-0000-4000-8000-000000000002']
const first = '20000000-0000-4000-8000-000000000001'
const second = '20000000-0000-4000-8000-000000000002'
const thresholds = { checks: ['rate==1'], dropped_iterations: ['count==0'] }
const timings = {}
const errors = {}
const unexpected = new Rate('unexpected_http')
thresholds.unexpected_http = [{ threshold: 'rate<=0.05', abortOnFail: true, delayAbortEval: '30s' }]
const counts = {}
const budgets = { search: 300, compare: 300, read_gate: 300, open: 600, result: 600, close: 600,
  upload: 1000, completion: 10000, poll: 0, final_gate: 300 }
for (const [name, budget] of Object.entries(budgets)) {
  timings[name] = new Trend('lab_' + name, true)
  thresholds['lab_' + name] = [full && measuring && budget ? 'p(95)<=' + budget : 'max>=0']
  if (name !== 'completion') {
    errors[name] = new Rate('error_' + name)
    thresholds['error_' + name] = [full ? 'rate<0.01' : 'rate==0']
  }
}
function scenario(name, rate, seconds, vus) {
  counts[name] = new Counter('done_' + name)
  if (measuring) thresholds['done_' + name] = ['count==' + duration * rate / seconds]
  // Starts at t=0. End scheduling between the last slot and the next window's first slot.
  const end = duration * 1000 - Math.min(50, 500 * seconds / rate)
  return { executor: 'constant-arrival-rate', exec: name, duration: end + 'ms', rate,
    timeUnit: seconds + 's', preAllocatedVUs: vus, maxVUs: vus, gracefulStop: '45s' }
}
const scenarios = {
  read: scenario('read', full ? 10 : 2, 1, full ? 20 : 4),
  manual: scenario('manual', full ? 2 : 1, full ? 1 : 4, full ? 12 : 4),
  upload: scenario('upload', 1, full ? 2 : 10, full ? 20 : 4),
}
export const options = {
  scenarios, thresholds, maxRedirects: 0, summaryTrendStats: ['count', 'med', 'p(95)', 'p(99)', 'max'],
  systemTags: ['name', 'scenario', 'status', 'method', 'check'],
}

function ensure(value, label) {
  if (!check(value, { [label]: Boolean })) exec.test.abort(label)
}
function login() {
  const result = http.post(tokenEndpoint, {
    client_id: 'rl-ci', grant_type: 'client_credentials', client_secret: __ENV.RL_SERVICE_SECRET,
  }, { tags: { name: 'token' }, timeout: '5s' })
  ensure(result.status === 200 && result.json('access_token'), 'Autenticação de serviço')
  return { token: result.json('access_token'), until: Date.now() + 235000 }
}
let token
function auth(data) {
  if (!token) token = data
  if (Date.now() >= token.until) token = login()
  return { Authorization: 'Bearer ' + token.token }
}
export function setup() {
  ensure(/^rlqa-[a-f0-9]{16}$/.test(marker) && ['warmup', 'measure'].includes(phase), 'Ambiente de QA')
  const identity = login()
  const res = http.get(base + '/test-runs/' + first, { headers: auth(identity), tags: { name: 'preflight' } })
  ensure(res.status === 200 && res.json('version') === marker + '-1' && res.json('items').length === 20,
    'Massa exclusiva de QA')
  return identity
}

function call(data, name, path, method = 'GET', payload, headers = {}, expected = 200) {
  const file = name === 'upload'
  const response = http.request(method, base + path, file ? payload : JSON.stringify(payload), {
    headers: { ...auth(data), ...(!file && payload ? { 'Content-Type': 'application/json' } : {}), ...headers },
    timeout: '5s', tags: { name },
  })
  timings[name].add(response.timings.duration)
  errors[name].add(response.status !== expected)
  unexpected.add(response.status !== expected)
  if (name === 'poll' && (response.status === 0 || response.status >= 500)) return {}
  ensure(response.status === expected, name + ' HTTP ' + expected)
  return response.json()
}

export function read(data) {
  const list = call(data, 'search', '/test-runs?q=' + marker + '-100')
  const comparison = call(data, 'compare', '/test-runs/' + first + '/comparison?baselineId=' + second)
  const gate = call(data, 'read_gate', '/test-runs/' + first + '/quality-gate')
  ensure(list.items[0]?.version === marker + '-100' && gate.phase === 'LEGACY' && comparison.entries.length === 20
    && comparison.entries.every(e => e.change === 'STABLE'), 'Referência de consulta')
  counts.read.add(1)
}

const key = () => ({ 'Idempotency-Key': crypto.randomUUID() })
function create(data, cases) {
  return call(data, 'open', '/test-runs', 'POST', { version: phase + '-' + crypto.randomUUID(), caseIds: cases }, key(), 201)
}
function close(data, path, decision) {
  call(data, 'close', path + '/close', 'POST')
  const gate = call(data, 'final_gate', path + '/quality-gate')
  ensure(gate.phase === 'FINAL' && gate.decision === decision, 'Parecer esperado')
}
export function manual(data) {
  const run = create(data, [ids[0]])
  const path = '/test-runs/' + run.id
  const item = run.items[0]
  call(data, 'result', path + '/items/' + item.id + '/result', 'PUT', { status: 'PASSED', note: null },
    { ...key(), 'If-Match': item.resultEtag })
  close(data, path, 'PASSED')
  counts.manual.add(1)
}
export function upload(data) {
  const path = '/test-runs/' + create(data, ids).id
  const start = Date.now()
  let job = call(data, 'upload', path + '/imports', 'POST', { file: http.file(sample, 'qa.xml', 'application/xml') }, key(), 202)
  const target = path + '/imports/' + job.id
  while (Date.now() - start < 30000 && job.status !== 'COMPLETED') {
    sleep(1)
    job = call(data, 'poll', target)
    ensure(!['FAILED','REJECTED'].includes(job.status), 'Importação processável')
  }
  const elapsed = Date.now() - start
  ensure(elapsed <= 30000 && job.status === 'COMPLETED' && job.totals.applied === 2 && job.totals.skipped === 1
      && job.totals.unmatched === 1, 'Conciliação JUnit')
  timings.completion.add(elapsed)
  close(data, path, 'FAILED')
  counts.upload.add(1)
}

export function handleSummary(data) {
  const keep = /^(lab_|error_|done_|iterations$|dropped_iterations$|checks$|http_reqs$|vus_max$)/
  const metrics = Object.fromEntries(Object.entries(data.metrics).filter(([k]) => keep.test(k))
    .map(([k, item]) => [k, item.values]))
  return { stdout: 'LAB_RESULT ' + JSON.stringify(metrics) + '\n' }
}
