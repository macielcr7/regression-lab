import assert from 'node:assert/strict'

export class InvalidRun extends Error {}

export class HttpWindow {
  #events = []
  #errors = 0
  #latest = 0
  total = 0

  add(time, error) {
    this.total++
    this.#latest = Math.max(time, this.#latest)
    const first = this.#latest - 30000
    while (this.#events.length && this.#events[0].time <= first) {
      this.#errors -= this.#events.shift().error
    }
    // Different VUs can flush adjacent samples out of order.
    if (time > first) {
      const index = this.#events.findLastIndex(event => event.time <= time)
      this.#events.splice(index + 1, 0, { time, error })
      this.#errors += error
    }
    return this.#events.length >= 50 && this.#errors * 20 > this.#events.length
  }
}

function requireCondition(condition, reason) {
  if (!condition) throw new InvalidRun(reason)
}

export function checkIsolation(config, marker) {
  requireCondition(/^rlqa-[a-f0-9]{16}$/.test(marker) && config.name === marker, 'Unexpected QA project')
  const network = config.networks?.default
  requireCondition(network?.internal && !network.external && network.name === marker + '_default', 'Expected private QA network')
  for (const name of ['api', 'web', 'keycloak', 'db', 'worker', 'rabbitmq', 'k6']) {
    const service = config.services?.[name]
    requireCondition(service && !service.ports?.length && !service.network_mode
      && Object.keys(service.networks ?? {}).join() === 'default', 'Unexpected exposure of ' + name)
  }
  for (const volume of Object.values(config.volumes ?? {})) {
    requireCondition(!volume.external && volume.name?.startsWith(marker + '_'), 'Unexpected QA volume')
  }
  const generator = config.services.k6
  requireCondition(Number(generator.cpus) === 2 && Number(generator.mem_limit) === 2 * 1024 ** 3, 'Unexpected k6 limits')
}

export function checkSamples(report) {
  const m = report.measure
  requireCondition(m?.dropped_iterations?.count === 0, 'Missing counter or dropped iterations')
  requireCondition(report.resources?.length && !report.missingResourceSample, 'Missing resource samples')
  for (const name of ['search', 'compare', 'read_gate', 'open', 'result', 'close', 'upload', 'completion', 'poll', 'final_gate']) {
    const samples = m['lab_' + name]
    requireCondition(samples?.count > 0 && ['med', 'p(95)', 'p(99)'].every(k => Number.isFinite(samples[k])),
      'Missing samples for ' + name)
    if (name !== 'completion') requireCondition(Number.isFinite(m['error_' + name]?.rate), 'Missing errors for ' + name)
  }
}

export function checkIntegrity(report, invalidImports) {
  const { measure: m, expected: { reads, manual, uploads } } = report
  assert.deepEqual([m.done_read?.count, m.done_manual?.count, m.done_upload?.count], [reads, manual, uploads])
  assert.equal(m.checks?.rate, 1, 'Functional checks failed')
  assert.deepEqual(report.delta, [manual + uploads, manual + uploads * 2, uploads, manual + uploads, manual, uploads])
  assert.equal(invalidImports, '0', 'Import did not produce exactly two results in one processing attempt')
}
