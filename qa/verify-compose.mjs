import assert from 'node:assert/strict'
import { execFileSync, spawn } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import { mkdtempSync, readFileSync, rmdirSync, rmSync, writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { join } from 'node:path'
import { setTimeout as delay } from 'node:timers/promises'
import { fileURLToPath } from 'node:url'

const project = process.env.REGRESSION_LAB_QA_PROJECT ?? 'regression-lab-qa'
assert.match(project, /^regression-lab-qa(?:-[a-z0-9]+)*$/, 'Use um projeto Compose exclusivo de QA.')
const port = process.env.REGRESSION_LAB_WEB_PORT ?? '3000'
const base = new URL('http://127.0.0.1:' + port)
const composeFile = fileURLToPath(new URL('../compose.yaml', import.meta.url))
const proxyFile = fileURLToPath(new URL('compose.proxy.yaml', import.meta.url))
const sourceFiles = ['compose', '-p', project, '-f', composeFile, '-f', proxyFile]
const idempotencyKey = randomUUID()
const casesPath = '/api/v1/test-cases'
const runsPath = '/api/v1/test-runs'
const reportFile = new URL('../specs/v0.3/examples/junit-checkout.xml', import.meta.url)
const outboxRecovery = readFileSync(new URL('../ops/recover-import-outbox.sql', import.meta.url), 'utf8')

function docker(args, options = {}) {
  return execFileSync('docker', args, { encoding: 'utf8', stdio: 'pipe', timeout: 150_000, ...options }).trim()
}

function source(...args) {
  return docker([...sourceFiles, ...args])
}

function containerId(service) {
  const id = source('ps', '-q', service)
  assert.ok(id, 'Suba primeiro os serviços do projeto de QA.')
  return id
}

function apiIp(container) {
  const networks = JSON.parse(docker(['inspect', '--format', '{{json .NetworkSettings.Networks}}', container]))
  return networks[project + '_default'].IPAddress
}

async function api(url, path, { method = 'GET', data, headers = {}, status = 200 } = {}) {
  const form = data instanceof FormData
  const response = await fetch(new URL(path, url), {
    method,
    headers: { ...(data && !form && { 'Content-Type': 'application/json' }), ...headers },
    body: data && (form ? data : JSON.stringify(data)),
    signal: AbortSignal.timeout(10_000),
  })
  const body = await response.text()
  assert.equal(response.status, status, method + ' ' + path + '\n' + body)
  return { headers: response.headers, data: JSON.parse(body) }
}

async function until(check, description, timeout = 60_000) {
  const end = performance.now() + timeout
  while (performance.now() < end) {
    const observed = await check()
    if (observed) return observed
    await delay(350)
  }
  assert.fail(description)
}

async function importResult(url, location) {
  return until(async () => {
    const { data: job } = await api(url, location)
    assert.ok(job.status !== 'FAILED' && job.status !== 'REJECTED', JSON.stringify(job))
    return job.status === 'COMPLETED' && job
  }, 'A importação não terminou depois da retomada.')
}

function importRequest(key) {
  const data = new FormData()
  data.set('file', new Blob([readFileSync(reportFile)], { type: 'text/xml' }), 'junit-checkout.xml')
  data.set('buildUrl', 'https://example.com/builds/qa')
  return { method: 'POST', data, headers: { 'Idempotency-Key': key }, status: 202 }
}

async function verifyBrokerRecovery() {
  const caseIds = []
  for (const testName of ['appliesValidCoupon', 'rejectsExpiredCoupon']) {
    const { data } = await api(base, casesPath, {
      method: 'POST', headers: { 'Idempotency-Key': randomUUID() }, status: 201,
      data: {
        title: 'Caso de importação ' + testName, steps: ['Executar checkout.'], expectedResult: 'Validar o cupom.',
        automationRef: { className: 'CheckoutTest', testName },
      },
    })
    caseIds.push(data.id)
  }
  const { data: run } = await api(base, runsPath, {
    method: 'POST', headers: { 'Idempotency-Key': randomUUID() }, status: 201,
    data: { version: 'v-broker-' + randomUUID(), caseIds },
  })
  const runPath = runsPath + '/' + run.id
  const imports = runPath + '/imports'
  const key = randomUUID()
  const originalApi = containerId('api')
  let location
  source('stop', 'rabbitmq')
  try {
    const first = await api(base, imports, importRequest(key))
    const replay = await api(base, imports, importRequest(key))
    location = first.headers.get('Location')
    assert.equal(first.data.status, 'QUEUED')
    assert.equal(first.data.processingAttempts, 0)
    assert.equal(replay.data.id, first.data.id)
    assert.equal(replay.headers.get('Location'), location)
    assert.equal(replay.headers.get('Idempotency-Replayed'), 'true')
    assert.equal((await api(base, imports)).data.totalElements, 1)
    await api(base, runPath + '/items/' + run.items[0].id + '/result', {
      method: 'PUT', data: { status: 'PASSED', note: 'Gravado durante a espera.' },
      headers: { 'If-Match': run.items[0].resultEtag, 'Idempotency-Key': randomUUID() },
    })
  } finally {
    source('start', 'rabbitmq')
  }
  const job = await importResult(base, location)
  assert.equal(containerId('api'), originalApi)
  assert.equal(job.processingAttempts, 1)
  assert.deepEqual(job.totals,
    { total: 4, applied: 1, skipped: 1, invalidIdentity: 0, ambiguous: 0, unmatched: 1, conflicts: 1 })
  const second = (await api(base, runPath + '/items/' + run.items[1].id + '/attempts')).data
  assert.equal(second.totalElements, 1)
  assert.equal(second.items[0].importId, job.id)
  assert.equal(second.items[0].origin, 'IMPORTED')
  console.log('Broker retomado com um upload idempotente, uma tentativa aplicada e um conflito preservado.')
  return { imports, runPath }
}

async function holdPublishedImport(imports) {
  const key = randomUUID()
  const pending = await api(base, imports, importRequest(key))
  const location = pending.headers.get('Location')
  assert.match(pending.data.id, /^[0-9a-f-]{36}$/)
  await until(() => source('exec', '-T', 'db', 'psql', '-U', 'regressionlab', '-d', 'regressionlab',
    '-At', '-c', "SELECT published_at IS NOT NULL FROM outbox_events WHERE type = 'PROCESS' AND import_id = '"
      + pending.data.id + "'") === 't', 'A outbox não entregou o evento de restauração.', 45_000)
  assert.equal((await api(base, location)).data.status, 'QUEUED')
  return { key, location }
}

function recoveryCount() {
  const result = source('exec', '-T', 'worker', 'wget', '-qO-',
    'http://127.0.0.1:8080/actuator/metrics/regressionlab.imports.delivery.recovery')
  return JSON.parse(result).measurements.find(sample => sample.statistic === 'COUNT').value
}

async function verifyDatabaseRecovery(runPath, imports) {
  const runId = runPath.split('/').at(-1)
  assert.match(runId, /^[0-9a-f-]{36}$/)
  const recoveryBefore = recoveryCount()
  source('pause', 'worker')
  let paused = true
  let databaseStopped = false
  let lockHolder
  let pending
  try {
    pending = await holdPublishedImport(imports)
    const lockTag = 'regression-lab-qa-lock'
    lockHolder = spawn('docker', [...sourceFiles, 'exec', '-T', '-e', 'PGAPPNAME=' + lockTag, 'db', 'psql',
      '-v', 'ON_ERROR_STOP=1', '-U', 'regressionlab', '-d', 'regressionlab',
      '-c', "BEGIN; SELECT id FROM test_runs WHERE id = '" + runId + "' FOR UPDATE; SELECT pg_sleep(90);"],
    { stdio: 'ignore', windowsHide: true })
    const lockError = new Promise((_, reject) => lockHolder.once('error', reject))
    await Promise.race([lockError, until(() => source('exec', '-T', 'db', 'psql', '-U', 'regressionlab',
      '-d', 'regressionlab', '-At', '-c',
      "SELECT EXISTS (SELECT 1 FROM pg_stat_activity WHERE application_name = '" + lockTag
        + "' AND wait_event = 'PgSleep')") === 't', 'Não foi possível isolar a transação da rodada.', 15_000)])
    source('unpause', 'worker')
    paused = false
    await until(async () => (await api(base, pending.location)).data.status === 'PROCESSING',
      'O worker não iniciou a tentativa antes da falha do banco.', 20_000)
    source('stop', '-t', '1', 'db')
    databaseStopped = true
    await until(() => recoveryCount() > recoveryBefore, 'O worker não registrou a recuperação da entrega.', 60_000)
  } finally {
    if (lockHolder && lockHolder.exitCode === null) lockHolder.kill()
    if (databaseStopped) source('start', 'db')
    if (paused) source('unpause', 'worker')
  }
  await until(async () => {
    const response = await fetch(new URL(casesPath + '?size=1', base), { signal: AbortSignal.timeout(5_000) })
      .catch(() => undefined)
    await response?.body?.cancel()
    return response?.ok
  }, 'A API não voltou depois da recuperação do PostgreSQL.')
  const job = await importResult(base, pending.location)
  assert.equal(job.processingAttempts, 1)
  assert.equal(job.totals.applied, 2)
  console.log('Queda do PostgreSQL durante a aplicação recuperada na mesma tentativa lógica.')
}

async function verifyProxy(runPath, snapshot) {
  const apiBefore = containerId('api')
  const webBefore = containerId('web')
  const initialIp = apiIp(apiBefore)
  assert.match(initialIp, /^\d+\.\d+\.\d+\.\d+$/)
  const lastDot = initialIp.lastIndexOf('.') + 1
  const nextIp = process.env.REGRESSION_LAB_QA_NEXT_API_IP
    ?? initialIp.slice(0, lastDot) + (initialIp.endsWith('.20') ? '10' : '20')
  assert.notEqual(nextIp, initialIp, 'Informe um IP diferente do atual.')

  docker([...sourceFiles, 'up', '-d', '--no-deps', '--no-build', '--force-recreate', '--wait', '--wait-timeout', '60', 'api'],
    { env: { ...process.env, REGRESSION_LAB_QA_API_IP: nextIp } })
  const started = performance.now()
  const apiAfter = containerId('api')
  assert.notEqual(apiAfter, apiBefore)
  assert.equal(apiIp(apiAfter), nextIp)
  assert.equal(containerId('web'), webBefore)

  let response
  while (performance.now() - started < 20_000) {
    response = await fetch(new URL(runPath, base), {
      cache: 'no-store',
      signal: AbortSignal.timeout(Math.max(1, Math.min(1_000, Math.floor(20_000 - (performance.now() - started))))),
    }).catch(() => undefined)
    if (response?.ok) break
    await response?.body?.cancel()
    await delay(250)
  }
  assert.equal(response?.status, 200, 'A consulta deve responder em 20 segundos após o retorno da saúde da API.')
  const elapsed = (performance.now() - started) / 1_000
  assert.ok(elapsed <= 20)
  assert.ok(response.headers.get('X-Request-Id'))
  assert.deepEqual(await response.json(), snapshot)
  const page = await api(base, runsPath + '?status=CLOSED&page=0&size=1')
  assert.equal(page.data.size, 1)
  assert.equal(page.data.page, 0)
  assert.equal(page.data.items.length, 1)
  assert.equal(page.data.items[0].status, 'CLOSED')
  assert.ok(page.headers.get('X-Request-Id'))
  console.log('Proxy recuperado em %ss após a saúde da API (%s → %s).', elapsed.toFixed(2), initialIp, nextIp)
}

async function verifyRestore(runPath, attemptsPath, originalRun, originalAttempts, opening, location, testCaseId, imports) {
  const suffix = randomUUID().slice(0, 8)
  const restoreProject = project + '-restore-' + suffix
  const directory = mkdtempSync(join(tmpdir(), 'regression-lab-qa-'))
  const overlay = join(directory, 'restore.yaml')
  const dump = 'regression-lab.dump'
  const sourceDump = '/tmp/regression-lab-' + suffix + '.dump'
  const restoreFiles = ['compose', '-p', restoreProject, '-f', composeFile, '-f', overlay]
  const restoreEnv = { ...process.env, REGRESSION_LAB_WEB_PORT: '0', REGRESSION_LAB_DEMO_ENABLED: 'false' }
  const restore = (...args) => docker([...restoreFiles, ...args], { env: restoreEnv })
  let restoreStarted = false
  source('stop', 'worker')
  try {
    const pending = await holdPublishedImport(imports)
    const originalBroker = containerId('rabbitmq')
    source('up', '-d', '--no-deps', '--no-build', '--force-recreate', '--wait', '--wait-timeout', '60', 'rabbitmq')
    assert.notEqual(containerId('rabbitmq'), originalBroker)
    const queues = source('exec', '-T', 'rabbitmq', 'rabbitmqctl', '-q', 'list_queues', 'name', 'messages_ready')
    assert.match(queues, /^test-run-imports\.process\s+[1-9]\d*$/m)
    console.log('A fila manteve o evento pendente após recriar o RabbitMQ com o mesmo volume.')
    const apiImage = docker(['inspect', '--format', '{{.Config.Image}}', containerId('api')])
    const webImage = docker(['inspect', '--format', '{{.Config.Image}}', containerId('web')])
    writeFileSync(overlay, 'services:\n  api:\n    image: ' + JSON.stringify(apiImage)
      + '\n  worker:\n    image: ' + JSON.stringify(apiImage)
      + '\n  web:\n    image: ' + JSON.stringify(webImage) + '\n')

    source('exec', '-T', 'db', 'pg_dump', '-U', 'regressionlab', '-d', 'regressionlab', '-Fc', '-f', sourceDump)
    docker([...sourceFiles, 'cp', 'db:' + sourceDump, './' + dump], { cwd: directory })

    restoreStarted = true
    restore('up', '-d', '--wait', '--wait-timeout', '60', 'db')
    docker([...restoreFiles, 'cp', './' + dump, 'db:/tmp/' + dump], { cwd: directory, env: restoreEnv })
    restore('exec', '-T', 'db', 'pg_restore', '--exit-on-error', '--single-transaction', '--no-owner',
      '-U', 'regressionlab', '-d', 'regressionlab', '/tmp/' + dump)
    docker([...restoreFiles, 'exec', '-T', 'db', 'psql', '-v', 'ON_ERROR_STOP=1', '-U', 'regressionlab',
      '-d', 'regressionlab'], { env: restoreEnv, input: outboxRecovery })
    restore('up', '-d', '--no-build', '--pull', 'never', '--wait', '--wait-timeout', '90')

    const restoredAddress = restore('port', 'web', '80')
    assert.match(restoredAddress, /^127\.0\.0\.1:\d+$/)
    const restoredBase = new URL('http://' + restoredAddress)
    assert.equal((await api(restoredBase, casesPath + '/' + testCaseId)).data.id, testCaseId)
    assert.deepEqual((await api(restoredBase, runPath)).data, originalRun)
    assert.deepEqual((await api(restoredBase, attemptsPath)).data, originalAttempts)
    const replay = await api(restoredBase, runsPath, opening)
    assert.equal(replay.headers.get('Idempotency-Replayed'), 'true')
    assert.equal(replay.headers.get('Location'), location)
    assert.deepEqual(replay.data, originalRun)
    const restoredImport = await importResult(restoredBase, pending.location)
    assert.equal(restoredImport.totals.applied, 2)
    assert.equal(restoredImport.processingAttempts, 1)
    const importReplay = await api(restoredBase, imports, importRequest(pending.key))
    assert.equal(importReplay.headers.get('Location'), pending.location)
    assert.equal(importReplay.headers.get('Idempotency-Replayed'), 'true')
    assert.deepEqual(importReplay.data, restoredImport)
    console.log('Backup restaurado em outro volume com histórico, replay e importação retomada.')
  } catch (error) {
    if (restoreStarted) console.error(restore('logs', '--no-color', '--tail', '10'))
    throw error
  } finally {
    source('start', 'worker')
    if (restoreStarted) restore('down', '--volumes')
    source('exec', '-T', 'db', 'rm', '-f', sourceDump)
    rmSync(join(directory, dump), { force: true })
    rmSync(overlay, { force: true })
    rmdirSync(directory)
  }
}

assert.equal(source('port', 'web', '80'), '127.0.0.1:' + port, 'Use a porta web publicada pelo projeto de QA.')
const { data: testCase } = await api(base, casesPath, {
  method: 'POST',
  data: { title: 'Caso sintético de recuperação', steps: ['Abrir a rodada.'], expectedResult: 'Rodada disponível.' },
  headers: { 'Idempotency-Key': randomUUID() },
  status: 201,
})
const opening = {
  method: 'POST',
  data: { version: 'v-recuperacao-' + randomUUID(), caseIds: [testCase.id] },
  headers: { 'Idempotency-Key': idempotencyKey },
  status: 201,
}
const opened = await api(base, runsPath, opening)
const runPath = runsPath + '/' + opened.data.id
assert.equal(opened.headers.get('Location'), runPath)
const itemPath = runPath + '/items/' + opened.data.items[0].id
const firstResult = await api(base, itemPath + '/result', {
  method: 'PUT',
  headers: { 'If-Match': opened.data.items[0].resultEtag, 'Idempotency-Key': randomUUID() },
  data: { status: 'FAILED', note: 'Reprovação antes do backup.', defectUrl: 'https://example.com/defeitos/42' },
})
await api(base, itemPath + '/result', {
  method: 'PUT',
  headers: { 'If-Match': firstResult.data.items[0].resultEtag, 'Idempotency-Key': randomUUID() },
  data: { status: 'PASSED', note: 'Reexecução aprovada.' },
})
await api(base, runPath + '/close', { method: 'POST' })
const snapshot = (await api(base, runPath)).data
const attemptsPath = itemPath + '/attempts?page=0&size=2'
const history = (await api(base, attemptsPath)).data
assert.equal(history.totalElements, 2)
assert.deepEqual(history.items.map(({ status }) => status), ['PASSED', 'FAILED'])

await verifyProxy(runPath, snapshot)
const importRun = await verifyBrokerRecovery()
await verifyDatabaseRecovery(importRun.runPath, importRun.imports)
await verifyRestore(runPath, attemptsPath, snapshot, history, opening, opened.headers.get('Location'), testCase.id,
  importRun.imports)
