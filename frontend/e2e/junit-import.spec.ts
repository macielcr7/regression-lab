import { expect, test } from '@playwright/test'
import { randomUUID } from 'node:crypto'
import { readFile } from 'node:fs/promises'
import { fileURLToPath } from 'node:url'

const fixture = fileURLToPath(new URL('../../specs/v0.3/examples/junit-checkout.xml', import.meta.url))

test('reenvia o mesmo XML após perda de resposta e revisa o histórico automatizado', async ({ page, request }, testInfo) => {
  test.setTimeout(90_000)
  const suffix = testInfo.project.name + '-' + randomUUID()
  const cases = [
    { title: 'Cupom válido ' + suffix, testName: 'appliesValidCoupon' },
    { title: 'Cupom expirado ' + suffix, testName: 'rejectsExpiredCoupon' },
  ]
  const caseIds: string[] = []
  for (const entry of cases) {
    const response = await request.post('/api/v1/test-cases', {
      headers: { 'Idempotency-Key': randomUUID() },
      data: { title: entry.title, steps: ['Aplicar o cupom.'], expectedResult: 'Resultado esperado.',
        automationRef: { className: 'CheckoutTest', testName: entry.testName } },
    })
    expect(response.status()).toBe(201)
    caseIds.push((await response.json()).id as string)
  }
  const opened = await request.post('/api/v1/test-runs', {
    headers: { 'Idempotency-Key': randomUUID() }, data: { version: 'v-import-' + suffix, caseIds },
  })
  expect(opened.status()).toBe(201)
  const run = await opened.json() as { id: string; items: { id: string }[] }
  const writes: { key: string; location: string; replayed?: string; contentType: string }[] = []
  await page.route('**/api/v1/test-runs/' + run.id + '/imports', async (route) => {
    if (route.request().method() !== 'POST') return route.continue()
    const response = await route.fetch()
    expect(response.status()).toBe(202)
    writes.push({ key: route.request().headers()['idempotency-key'], location: response.headers().location,
      replayed: response.headers()['idempotency-replayed'], contentType: route.request().headers()['content-type'] })
    if (writes.length === 1) await route.abort('failed')
    else await route.fulfill({ response })
  })

  await page.goto('/runs/' + run.id)
  await expect(page.getByText('Nenhuma importação encontrada')).toBeVisible()
  await page.getByRole('link', { name: 'Importar resultados' }).focus()
  await page.keyboard.press('Enter')
  const file = page.getByLabel('Arquivo JUnit XML')
  const build = page.getByLabel('Link do build')
  await expect(file).toBeFocused()
  await page.keyboard.press('Tab')
  await expect(build).toBeFocused()
  await page.getByRole('button', { name: 'Importar resultados' }).click()
  await expect(file).toBeFocused()
  await expect(file).toHaveAttribute('aria-invalid', 'true')
  await file.setInputFiles({ name: 'vazio.xml', mimeType: 'application/xml', buffer: Buffer.alloc(0) })
  await page.getByRole('button', { name: 'Importar resultados' }).click()
  await expect(file).toHaveAccessibleDescription(/arquivo selecionado está vazio/)
  expect(writes).toHaveLength(0)
  await file.setInputFiles({ name: 'grande.xml', mimeType: 'application/xml', buffer: Buffer.alloc(5 * 1024 * 1024 + 1) })
  await page.getByRole('button', { name: 'Importar resultados' }).click()
  await expect(file).toHaveAccessibleDescription(/no máximo 5 MiB/)
  await file.setInputFiles({ name: 'junit-checkout.xml', mimeType: 'application/xml', buffer: await readFile(fixture) })
  await build.fill('https://user:password@example.com/build')
  await page.getByRole('button', { name: 'Importar resultados' }).click()
  await expect(build).toBeFocused()
  await expect(build).toHaveAccessibleDescription('Informe um endereço HTTP ou HTTPS válido.')
  const buildUrl = 'https://example.com/builds/' + suffix
  await build.fill(buildUrl)
  await page.getByRole('button', { name: 'Importar resultados' }).click()
  await expect(page.getByRole('alert')).toContainText('Você pode reenviar os mesmos dados.')
  await expect(file).toHaveValue(/junit-checkout\.xml$/)
  await expect(build).toHaveValue(buildUrl)
  await page.getByRole('button', { name: 'Importar resultados' }).click()
  await expect(page.getByRole('heading', { name: 'Detalhe da importação' })).toBeVisible()
  expect(writes).toHaveLength(2)
  expect(writes[0].key).toMatch(/^[0-9a-f-]{36}$/)
  expect(writes[0].contentType).toMatch(/^multipart\/form-data; boundary=/)
  expect(writes[0].replayed).toBe('false')
  expect(writes[1].key).toBe(writes[0].key)
  expect(writes[1].location).toBe(writes[0].location)
  expect(writes[1].replayed).toBe('true')
  const detailUrl = new URL(page.url()).pathname
  expect(detailUrl).toBe(writes[0].location.replace('/api/v1/test-runs/', '/runs/'))

  await expect(page.getByRole('status').filter({ hasText: 'Concluída' })).toBeVisible({ timeout: 45_000 })
  await expect(page.getByRole('link', { name: 'Abrir build' })).toHaveAttribute('href', buildUrl)
  await expect(page.getByText('Resumo da importação')).toBeVisible()
  await page.getByLabel('Classificação').selectOption('UNMATCHED')
  await expect(page.getByText('CheckoutTest / offersFreeShipping')).toBeVisible()
  await page.getByLabel('Classificação').selectOption('SKIPPED')
  await expect(page.getByText('CheckoutTest / displaysCartInAnotherLocale')).toBeVisible()
  await page.getByLabel('Classificação').selectOption('APPLIED')
  await expect(page.getByText('CheckoutTest / appliesValidCoupon')).toBeVisible()
  const detailReads: string[] = []
  page.on('request', (read) => {
    if (new URL(read.url()).pathname === writes[0].location && read.method() === 'GET') detailReads.push(read.url())
  })
  await page.getByRole('link', { name: 'Ver caso da rodada' }).first().click()
  const item = page.locator('#item-' + run.items[0].id)
  await expect(item).toBeFocused()
  await expect(item).toContainText('Automatizada')
  await expect(item.getByRole('link', { name: 'Abrir build' })).toHaveAttribute('href', buildUrl)
  expect(detailReads).toHaveLength(0)
  await item.getByRole('link', { name: 'Ver importação' }).click()
  await expect(page).toHaveURL(new RegExp(detailUrl + '$'))
  await page.reload()
  await expect(page.getByRole('status').filter({ hasText: 'Concluída' })).toBeVisible()
  await page.getByRole('link', { name: 'Rodada', exact: true }).click()
  await page.getByRole('button', { name: 'Encerrar rodada' }).click()
  await page.getByRole('button', { name: 'Confirmar encerramento' }).click()
  await expect(page.getByRole('link', { name: 'Importar resultados' })).toHaveCount(0)
  await page.getByRole('link', { name: /junit-checkout\.xml/ }).click()
  await expect(page.getByRole('heading', { name: 'Detalhe da importação' })).toBeVisible()
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
})

test('recupera o estado após falha temporária e consulta em página visível', async ({ page }) => {
  test.setTimeout(30_000)
  const runId = '33333333-3333-4333-8333-333333333333'
  const importId = '77777777-7777-4777-8777-777777777777'
  const detail = {
    id: importId, runId, fileName: 'junit-checkout.xml', buildUrl: null, status: 'RETRY_SCHEDULED',
    processingAttempts: 1, submittedAt: '2026-01-12T14:00:00Z', updatedAt: '2026-01-12T14:00:03Z',
    nextRetryAt: '2026-01-12T14:00:13Z', finishedAt: null, totals: null, error: null,
  }
  let calls = 0
  let terminal = 'COMPLETED'
  const entryQueries: string[] = []
  await page.route('**/api/v1/test-runs/' + runId + '/imports/' + importId, async (route) => {
    calls++
    if (calls === 2) return route.abort('failed')
    const body = calls === 1 ? detail : terminal === 'COMPLETED'
      ? { ...detail, status: terminal, nextRetryAt: null, finishedAt: detail.updatedAt,
        totals: { total: 1, applied: 0, skipped: 0, invalidIdentity: 0, ambiguous: 0, unmatched: 0, conflicts: 1 } }
      : terminal === 'REJECTED' || terminal === 'FAILED'
        ? { ...detail, status: terminal, nextRetryAt: null, finishedAt: detail.updatedAt,
          error: { code: terminal === 'REJECTED' ? 'JUNIT_XML_INVALID' : 'IMPORT_PROCESSING_FAILED', detail: 'Error' } }
        : { ...detail, status: terminal, nextRetryAt: null }
    await route.fulfill({ json: body })
  })
  await page.route('**/api/v1/test-runs/' + runId + '/imports/' + importId + '/entries?*', async (route) => {
    const query = new URL(route.request().url()).searchParams
    entryQueries.push(query.toString())
    const pageNumber = Number(query.get('page'))
    const filtered = query.get('disposition') === 'CONFLICT'
    await route.fulfill({ json: { page: pageNumber, size: 20, totalElements: filtered ? 1 : 2, totalPages: filtered ? 1 : 2,
      items: [{ position: pageNumber + 1, className: 'CheckoutTest',
        testName: pageNumber ? 'otherTest' : 'appliesValidCoupon', sourceStatus: 'PASSED',
        disposition: pageNumber ? 'UNMATCHED' : 'CONFLICT', itemId: null, attemptId: null }] } })
  })
  await page.goto('/runs/' + runId + '/imports/' + importId)
  await expect(page.getByRole('status').filter({ hasText: 'Nova tentativa agendada' })).toBeVisible()
  await expect(page.getByText('Próxima tentativa')).toBeVisible()
  await page.evaluate(() => {
    Object.defineProperty(document, 'visibilityState', { configurable: true, value: 'hidden' })
    document.dispatchEvent(new Event('visibilitychange'))
  })
  await page.waitForTimeout(3200)
  expect(calls).toBe(1)
  await page.evaluate(() => {
    Object.defineProperty(document, 'visibilityState', { configurable: true, value: 'visible' })
    document.dispatchEvent(new Event('visibilitychange'))
  })
  await expect(page.getByRole('alert')).toContainText('Não foi possível atualizar o estado.')
  await expect(page.getByRole('status').filter({ hasText: 'Concluída' })).toBeVisible({ timeout: 10_000 })
  await expect(page.locator('.entry-list').getByText('Conflito', { exact: true })).toBeVisible()
  await page.getByRole('button', { name: 'Próxima página' }).click()
  await expect(page.getByText('CheckoutTest / otherTest')).toBeVisible()
  await page.getByLabel('Classificação').selectOption('CONFLICT')
  await expect(page.getByText('CheckoutTest / appliesValidCoupon')).toBeVisible()
  expect(entryQueries.some((query) => new URLSearchParams(query).get('page') === '1')).toBe(true)
  expect(entryQueries.some((query) => {
    const params = new URLSearchParams(query)
    return params.get('page') === '0' && params.get('disposition') === 'CONFLICT'
  })).toBe(true)
  await page.reload()
  await expect(page.getByRole('status').filter({ hasText: 'Concluída' })).toBeVisible()
  terminal = 'REJECTED'
  await page.reload()
  await expect(page.getByRole('status').filter({ hasText: 'Rejeitada' })).toBeVisible()
  await expect(page.getByRole('alert')).toContainText('O arquivo não é um XML JUnit válido.')
  terminal = 'FAILED'
  await page.reload()
  await expect(page.getByRole('status').filter({ hasText: 'Falhou' })).toBeVisible()
  await expect(page.getByRole('alert')).toContainText('Não foi possível processar o relatório após as tentativas.')
  terminal = 'QUEUED'
  await page.reload()
  await expect(page.getByRole('status').filter({ hasText: 'Aguardando processamento' })).toBeVisible()
  terminal = 'PROCESSING'
  await page.reload()
  await expect(page.getByRole('status').filter({ hasText: 'Processando' })).toBeVisible()
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
})
