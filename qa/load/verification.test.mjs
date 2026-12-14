import { test } from 'node:test'
import assert from 'node:assert/strict'
import { HttpWindow, InvalidRun, checkIsolation, checkSamples, checkIntegrity } from './verification.mjs'

const marker = 'rlqa-1234567890abcdef'
function lab() {
  const services = Object.fromEntries(['api', 'web', 'keycloak', 'db', 'worker', 'rabbitmq', 'k6']
    .map(name => [name, { networks: { default: {} } }]))
  Object.assign(services.k6, { cpus: 2, mem_limit: '2147483648' })
  return {
    name: marker, services, networks: { default: { name: marker + '_default', internal: true } },
    volumes: { db: { name: marker + '_db' } },
  }
}

test('recusa o projeto errado, rede compartilhada, porta da API ou volume externo antes de iniciar', () => {
  checkIsolation(lab(), marker)
  assert.throws(() => checkIsolation(lab(), 'outro'), InvalidRun)
  for (const invalidate of [
    config => { config.networks.default.internal = false },
    config => { config.services.k6.networks.external = {} },
    config => { config.services.api.ports = [8080] },
    config => { config.volumes.db.external = true },
    config => { config.services.k6.cpus = 8 },
  ]) {
    const config = lab()
    invalidate(config)
    assert.throws(() => checkIsolation(config, marker), InvalidRun)
  }
})

function report() {
  const measure = {
    done_read: { count: 120 }, done_manual: { count: 15 }, done_upload: { count: 6 },
    checks: { rate: 1 }, dropped_iterations: { count: 0 },
  }
  for (const name of ['search', 'compare', 'read_gate', 'open', 'result', 'close', 'upload', 'completion', 'poll', 'final_gate']) {
    measure['lab_' + name] = { count: 6, med: 5, 'p(95)': 10, 'p(99)': 11 }
    if (name !== 'completion') measure['error_' + name] = { rate: 0 }
  }
  return { measure, resources: [{}], expected: { reads: 120, manual: 15, uploads: 6 }, delta: [21, 27, 6, 21, 15, 6] }
}

test('uma medição com descartes, amostras ausentes ou percentis incompletos fica inválida', () => {
  checkSamples(report())
  for (const invalidate of [
    r => { r.measure.dropped_iterations.count = 1 },
    r => { r.missingResourceSample = true },
    r => { r.measure.lab_upload.count = 0 },
    r => { delete r.measure.lab_completion['p(99)'] },
    r => { delete r.measure.error_poll },
  ]) {
    const result = report()
    invalidate(result)
    assert.throws(() => checkSamples(result), InvalidRun)
  }
})

test('reprova resultado duplicado, divergência no banco ou jornada incompleta', () => {
  checkIntegrity(report(), '0')
  assert.throws(() => checkIntegrity(report(), '1'), /Import/)
  for (const change of [
    r => { r.delta[1]++ },
    r => { r.delta[5]-- },
    r => { r.measure.done_manual.count-- },
    r => { r.measure.checks.rate = 0.9 },
  ]) {
    const result = report()
    change(result)
    assert.throws(() => checkIntegrity(result, '0'), assert.AssertionError)
  }
})

test('avalia 30 segundos de tráfego global com no mínimo 50 respostas e tolerância inclusiva de 5%', () => {
  const window = new HttpWindow()
  for (let i = 0; i < 49; i++) assert.equal(window.add(i, i < 3 ? 1 : 0), false)
  assert.equal(window.add(49, 0), true)
  assert.equal(window.add(30000, 0), false)
  for (let i = 0; i < 59; i++) window.add(61000 + i, i < 3 ? 1 : 0)
  assert.equal(window.add(61001, 0), false)
  assert.equal(window.add(61060, 1), true)
  assert.equal(window.add(91060, 0), false)
})
