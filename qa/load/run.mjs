import assert from 'node:assert/strict'
import { createInterface } from 'node:readline'
import { HttpWindow, InvalidRun, checkIsolation, checkSamples, checkIntegrity } from './verification.mjs'
import { spawn, spawnSync } from 'node:child_process'
import { randomBytes } from 'node:crypto'
import { readFileSync, mkdirSync, writeFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { setTimeout as delay } from 'node:timers/promises'

const profile = process.argv[2] ?? 'smoke'
assert.ok(['smoke', 'reference'].includes(profile), 'Expected smoke or reference')
assert.ok(process.argv.length < 4 || (process.argv.length === 4 && process.argv[3] === '--monitor'), 'Unexpected option')
const monitor = process.argv.includes('--monitor')
const cwd = fileURLToPath(new URL('../../', import.meta.url))
const marker = 'rlqa-' + randomBytes(8).toString('hex')
const env = { ...process.env, RL_QA_MARK: marker, RL_GRAFANA_PORT: '0', RL_TRACE_PROBABILITY: '0.1' }
for (const key of ['RL_BROWSER_SECRET', 'RL_SERVICE_SECRET', 'RL_READ_SECRET', 'RL_GRAFANA_PASSWORD',
  'RL_VIEWER_PASSWORD', 'RL_TESTER_PASSWORD', 'RL_ADMIN_PASSWORD', 'RL_GUEST_PASSWORD',
  'REGRESSION_LAB_DATABASE_PASSWORD', 'REGRESSION_LAB_RABBITMQ_PASSWORD']) env[key] = randomBytes(24).toString('hex')
const files = ['compose.yaml', 'compose.auth.yaml', ...(monitor ? ['compose.observability.yaml'] : []), 'qa/compose.load.yaml']
const args = ['compose', '-p', marker, ...files.flatMap(file => ['-f', file])]
const output = fileURLToPath(new URL('./results/', import.meta.url))
mkdirSync(output, { recursive: true })
const report = { profile, monitor, started: new Date().toISOString(), status: 'invalid' }
report.expected = profile === 'reference'
  ? { reads: 3000, manual: 600, uploads: 150 }
  : { reads: 120, manual: 15, uploads: 6 }
report.sampling = { intervalSeconds: 15, traceProbability: monitor ? 0.1 : 0 }
const deadline = Date.now() + 600000
function remaining(timeout) {
  const left = deadline - Date.now()
  if (left <= 0) throw new InvalidRun('Run exceeded ten minutes')
  return Math.min(left, timeout)
}

function run(command, args, input, timeout = 30000) {
  return spawnSync(command, args, { cwd, env, input, encoding: 'utf8', timeout, maxBuffer: 4194304 })
}
function compose(params, input, timeout = 30000) {
  const result = run('docker', [...args, ...params], input, params[0] === 'down' ? timeout : remaining(timeout))
  if (result.status !== 0) throw new Error('Compose failed at ' + params.slice(0, 3).join(' ') + ' (exit ' + result.status + ')')
  return result.stdout.trim()
}
const db = sql => compose(['exec', '-T', 'db', 'psql', '-XAt', '-v', 'ON_ERROR_STOP=1', '-v', 'mark=' + marker,
  '-U', 'regressionlab', '-d', 'regressionlab'], sql)
const snapshot = () => db(`select
 (select count(*) from test_runs where status='CLOSED'),
 (select count(*) from test_run_attempts),
 (select count(*) from test_run_imports where status='COMPLETED'),
 (select count(*) from test_runs where gate_report is not null),
 (select count(*) from test_runs where gate_decision='PASSED'),
 (select count(*) from test_runs where gate_decision='FAILED');`).split('|').map(Number)

async function drain() {
  const start = Date.now()
  while (Date.now() - start < 60000) {
    const pending = db(`select (select count(*) from outbox_events where published_at is null) +
      (select count(*) from test_run_imports where status <> 'COMPLETED') +
      (select count(*) from test_runs where status = 'OPEN');`)
    const queues = compose(['exec', '-T', 'rabbitmq', 'rabbitmqctl', '-q', 'list_queues',
      'name', 'messages_ready', 'messages_unacknowledged']).split('\n').filter(line => line.startsWith('test-run-imports.'))
    if (pending === '0' && queues.length === 2 && queues.every(line => /\s0\s+0\s*$/.test(line))) return Date.now() - start
    await delay(1000)
  }
  throw new Error('Queue drain or data reconciliation timed out')
}

function resources() {
  const samples = compose(['stats', '--no-stream', '--format', 'json']).split('\n').map(row => JSON.parse(row))
  const stats = samples.map(({ Name, CPUPerc, MemUsage }) => ({
    service: Name.slice(marker.length + 1).split('-')[0], cpu: CPUPerc, memory: MemUsage.split(' / ')[0],
  }))
  const overdue = db(`select coalesce(max(extract(epoch from now()-available_at)),0)
    from outbox_events where published_at is null and available_at <= now();`)
  return { at: new Date().toISOString(), overdueSeconds: Number(overdue), stats }
}

async function phase(name) {
  console.log('k6', name, profile)
  const window = new HttpWindow()
  let exceeded = false
  const result = await new Promise((resolve, reject) => {
    const process = spawn('docker', [...args, 'run', '--rm', '--no-deps', '-e', 'LAB_PHASE=' + name,
      '-e', 'LAB_PROFILE=' + profile, 'k6', 'run', '--quiet', '--log-format=raw', '/suite/scenarios.js'],
      { cwd, env, timeout: remaining((name === 'measure' ? 370 : 120) * 1000) })
    let stdout = ''
    let stderr = ''
    process.stdout.on('data', chunk => { stdout += chunk })
    createInterface({ input: process.stderr }).on('line', line => {
      const match = /^LAB_HTTP (\d+) ([01])$/.exec(line)
      if (!match) {
        stderr = (stderr + line + '\n').slice(-4096)
      } else if (!exceeded && window.add(Number(match[1]), Number(match[2]))) {
        exceeded = true
        process.kill('SIGTERM')
      }
    })
    process.on('error', reject)
    const timer = name === 'measure' && setInterval(() => {
      try { report.resources.push(resources()) } catch { report.missingResourceSample = true }
    }, 15000)
    process.on('close', status => {
      clearInterval(timer)
      resolve({ status, stdout, stderr })
    })
  })
  if (exceeded) throw new Error('Unexpected responses above 5% in a 30s window at ' + name)
  const raw = result.stdout?.split('\n').find(line => line.startsWith('LAB_RESULT '))
  if (raw) report[name] = JSON.parse(raw.slice(11))
  if (result.status === null || !raw) throw new InvalidRun('Incomplete metrics at ' + name)
  if (report[name].dropped_iterations?.count > 0) throw new InvalidRun('Dropped iterations at ' + name)
  if (result.status !== 0) {
    const codes = (result.stderr ?? '').match(/(ReferenceError|TypeError|GoError|ERRO|thresholds|abort)[^\n]{0,110}/gi) ?? []
    console.error(codes.slice(0, 3).map(line => line.replace(/[a-z0-9_.-]{26,}/gi, '[redacted]')))
    throw new Error('k6 failed at ' + name + ' (exit ' + result.status + ')')
  }
  const requests = Object.entries(report[name]).filter(([key]) => key.startsWith('error_'))
    .reduce((sum, [, value]) => sum + value.passes + value.fails, 0)
  if (!requests || requests !== window.total) throw new InvalidRun('Incomplete HTTP monitoring at ' + name)
}

let started = false
try {
  report.commit = run('git', ['rev-parse', 'HEAD']).stdout?.trim() || 'local'
  report.dirty = !!run('git', ['status', '--porcelain']).stdout?.trim()
  report.engine = run('docker', ['info', '--format', '{{.OperatingSystem}} {{.Architecture}} {{.NCPU}} CPU {{.MemTotal}} bytes']).stdout?.trim()
  const config = JSON.parse(compose(['--profile', 'load', 'config', '--format', 'json']))
  checkIsolation(config, marker)
  assert.equal(compose(['ps', '-aq']), '')
  started = true
  console.log('Starting isolated QA', marker)
  compose(['up', '-d', '--wait', '--build', '--wait-timeout', '210'], undefined, 420000)
  const images = compose(['images', '--format', 'json'])
  const rows = images.startsWith('[') ? JSON.parse(images) : images.split('\n').map(line => JSON.parse(line))
  report.images = rows.map(item => ({ image: item.Repository, tag: item.Tag, id: item.ID }))
  report.resources = []
  report.generator = { version: '1.6.1', cpus: 2, memory: '2 GiB' }
  db(readFileSync(new URL('./seed.sql', import.meta.url), 'utf8'))
  assert.deepEqual(snapshot(), [100, 2000, 0, 0, 0, 0])
  await phase('warmup')
  await drain()
  const before = snapshot()
  await phase('measure')
  report.drainMs = await drain()
  const { reads, manual, uploads } = report.expected
  checkSamples(report)
  report.delta = snapshot().map((n, i) => n - before[i])
  checkIntegrity(report, db(`select count(*) from test_run_imports j where
    (select count(*) from test_run_attempts a where a.import_id=j.id) <> 2
    or j.processing_attempts <> 1;`))
  report.status = 'passed'
  console.log('Integrity OK', reads + manual + uploads, 'iterations', report.delta)
} catch (error) {
  if (report.measure && !(error instanceof InvalidRun)) report.status = 'failed'
  report.failure = error.message.slice(0, 170)
  console.error(report.failure)
  process.exitCode = 1
} finally {
  report.finished = new Date().toISOString()
  const name = marker + '.json'
  writeFileSync(output + name, JSON.stringify(report, null, 2) + '\n')
  console.log('qa/load/results/' + name)
  if (started) compose(['down', '--volumes', '--remove-orphans'], undefined, 90000)
}
