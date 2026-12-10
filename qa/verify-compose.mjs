import assert from 'node:assert/strict'
import { execFileSync } from 'node:child_process'
import { randomUUID } from 'node:crypto'
import { mkdtempSync, rmdirSync, rmSync, writeFileSync } from 'node:fs'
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
  const response = await fetch(new URL(path, url), {
    method,
    headers: { ...(data && { 'Content-Type': 'application/json' }), ...headers },
    body: data && JSON.stringify(data),
    signal: AbortSignal.timeout(10_000),
  })
  const body = await response.text()
  assert.equal(response.status, status, method + ' ' + path + '\n' + body)
  return { headers: response.headers, data: JSON.parse(body) }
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

async function verifyRestore(runPath, attemptsPath, originalRun, originalAttempts, opening, location, testCaseId) {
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
  try {
    const apiImage = docker(['inspect', '--format', '{{.Config.Image}}', containerId('api')])
    const webImage = docker(['inspect', '--format', '{{.Config.Image}}', containerId('web')])
    writeFileSync(overlay, 'services:\n  api:\n    image: ' + JSON.stringify(apiImage)
      + '\n  web:\n    image: ' + JSON.stringify(webImage) + '\n')

    source('exec', '-T', 'db', 'pg_dump', '-U', 'regressionlab', '-d', 'regressionlab', '-Fc', '-f', sourceDump)
    docker([...sourceFiles, 'cp', 'db:' + sourceDump, './' + dump], { cwd: directory })

    restoreStarted = true
    restore('up', '-d', '--wait', '--wait-timeout', '60', 'db')
    docker([...restoreFiles, 'cp', './' + dump, 'db:/tmp/' + dump], { cwd: directory, env: restoreEnv })
    restore('exec', '-T', 'db', 'pg_restore', '--exit-on-error', '--single-transaction', '--no-owner',
      '-U', 'regressionlab', '-d', 'regressionlab', '/tmp/' + dump)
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
    console.log('Backup restaurado em volume separado com histórico, datas e replay preservados.')
  } catch (error) {
    if (restoreStarted) console.error(restore('logs', '--no-color', '--tail', '10'))
    throw error
  } finally {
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
await verifyRestore(runPath, attemptsPath, snapshot, history, opening, opened.headers.get('Location'), testCase.id)
