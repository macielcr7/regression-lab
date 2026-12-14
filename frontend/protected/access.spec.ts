import { expect, test } from '@playwright/test'
import type { APIRequestContext, Page } from '@playwright/test'
import { randomUUID } from 'node:crypto'
import { readFile } from 'node:fs/promises'

const session = '/api/v1/session'
const runs = '/api/v1/test-runs'
const policy = '/api/v1/quality-gate-policy'
const provider = 'http://127.0.0.1:' + (process.env.RL_OIDC_PORT ?? '8180')
const fixture = new URL('../../specs/v0.3/examples/junit-checkout.xml', import.meta.url)
const caseIds = ['11111111-1111-4111-8111-111111111111', '22222222-2222-4222-8222-222222222222']
const permissions = {
  viewer: ['READ'], tester: ['READ', 'EDIT_CATALOG', 'EXECUTE_RUN'],
  admin: ['READ', 'EDIT_CATALOG', 'EXECUTE_RUN', 'MANAGE_POLICY'], guest: [],
}

async function login(page: Page, role: keyof typeof permissions) {
  await page.goto('/runs?q=checkout')
  await page.getByRole('button', { name: 'Entrar com a conta da equipe' }).click()
  await page.locator('#username').waitFor()
  expect(new URL(page.url()).origin).toBe(provider)
  await page.locator('#username').fill(role)
  await page.locator('#password').fill(process.env['RL_' + role.toUpperCase() + '_PASSWORD']!)
  await page.locator('#kc-login').click()
  await page.waitForURL('**/runs?q=checkout')
  const [current, other] = await Promise.all([page.request.get(session), page.request.get(session)])
  expect(current.headers()['x-csrf-token'] === other.headers()['x-csrf-token']).toBe(true)
  expect((await current.json()).permissions).toEqual(permissions[role])
  const csrf = current.headers()['x-csrf-token']
  expect(!!csrf).toBe(true)
  return { 'X-CSRF-Token': csrf }
}

async function service(request: APIRequestContext, readOnly = false) {
  const response = await request.post(provider + '/realms/lab/protocol/openid-connect/token', {
    form: { grant_type: 'client_credentials', client_id: readOnly ? 'rl-reader' : 'rl-ci',
      client_secret: (readOnly ? process.env.RL_READ_SECRET : process.env.RL_SERVICE_SECRET)! },
  })
  expect(response.status()).toBe(200)
  return { Authorization: 'Bearer ' + (await response.json()).access_token }
}

// Use known cases plus absent resources. Writes use incomplete forms or missing targets
// so a granted request can reach input validation without changing the fixtures.
async function checkOperations(request: APIRequestContext, headers: Record<string, string>, grants: string[] | null) {
  const cases = '/api/v1/test-cases'
  const missing = randomUUID()
  const run = runs + '/' + missing
  const item = run + '/items/' + randomUUID()
  const job = run + '/imports/' + randomUUID()
  const refused = grants ? 403 : 401
  for (const path of [cases, cases + '/' + caseIds[0], cases + '/' + missing, policy, runs, run,
    run + '/quality-gate', run + '/comparison?baselineId=' + randomUUID(), item + '/attempts',
    run + '/imports', job, job + '/entries']) {
    const response = await request.get(path, { headers })
    expect(response.status(), 'GET ' + path).toBe(grants?.includes('READ') ? (path.includes(missing) ? 404 : 200) : refused)
  }
  const operations = [
    ['POST', cases, 'EDIT_CATALOG'], ['PUT', cases + '/' + missing, 'EDIT_CATALOG'],
    ['POST', cases + '/' + missing + '/archive', 'EDIT_CATALOG'],
    ['POST', runs, 'EXECUTE_RUN'], ['PUT', item + '/result', 'EXECUTE_RUN'],
    ['POST', run + '/close', 'EXECUTE_RUN'], ['PUT', policy, 'MANAGE_POLICY'],
  ]
  for (const [method, path, permission] of operations) {
    const response = await request.fetch(path, { method, headers, data: {} })
    expect(grants?.includes(permission) ? [400, 404, 422, 428] : [refused], method + ' ' + path).toContain(response.status())
  }
  const upload = await request.post(run + '/imports', {
    headers: { ...headers, 'Idempotency-Key': randomUUID() },
    multipart: { file: { name: 'qa.xml', buffer: await readFile(fixture), mimeType: 'application/xml' } },
  })
  expect(upload.status()).toBe(grants?.includes('EXECUTE_RUN') ? 404 : refused)
}

test('a matriz da API distingue anônimo, serviço de leitura e serviço de execução', async ({ request }) => {
  await checkOperations(request, {}, null)
  await checkOperations(request, await service(request, true), ['READ'])
  await checkOperations(request, await service(request), ['READ', 'EXECUTE_RUN'])
})

for (const role of ['viewer', 'tester', 'admin', 'guest'] as const) {
  test('permissões de ' + role + ' e proteção CSRF', async ({ page }) => {
    await page.setViewportSize({ width: 360, height: 780 })
    const headers = await login(page, role)
    const reader = role !== 'guest'
    const writer = role === 'tester' || role === 'admin'
    if (reader) {
      await expect(page.getByRole('heading', { name: 'Rodadas de teste' })).toBeVisible()
      await expect(page.getByRole('link', { name: 'Nova rodada' })).toHaveCount(writer ? 1 : 0)
      await page.goto('/policy')
      await expect(page.getByLabel('Aprovação mínima (%)')).toBeEnabled({ enabled: role === 'admin' })
    } else await expect(page.getByText('Perfil sem acesso')).toBeVisible()
    await checkOperations(page.request, headers, permissions[role])
    expect((await page.request.post(runs, { data: {} })).status()).toBe(403)
    expect((await page.request.post(session + '/logout')).status()).toBe(403)
    expect((await page.request.post(session + '/logout', { headers })).status()).toBe(204)
    expect((await page.request.get(runs)).status()).toBe(401)
  })
}

test('serviço envia JUnit, consulta o parecer e protege reenvio entre identidades', async ({ page, request }) => {
  expect((await request.get(runs)).status()).toBe(401)
  const headers = await service(request)
  const readOnly = await service(request, true)
  expect((await request.get(runs, { headers: readOnly })).status()).toBe(200)
  expect((await request.post(runs, { headers: readOnly, data: {} })).status()).toBe(403)
  expect((await request.post('/api/v1/test-cases', { headers, data: {} })).status()).toBe(403)
  expect((await request.put(policy, { headers, data: {} })).status()).toBe(403)
  const key = { 'Idempotency-Key': randomUUID() }
  const data = { version: 'qa-' + randomUUID(), caseIds }
  const created = await request.post(runs, { data, headers: { ...headers, ...key } })
  expect(created.status()).toBe(201)
  const path = runs + '/' + (await created.json()).id
  const replay = await request.post(runs, { data, headers: { ...headers, ...key } })
  expect(replay.headers()['idempotency-replayed']).toBe('true')
  const csrf = await login(page, 'tester')
  expect((await page.request.get(runs, { headers })).status()).toBe(401)
  expect((await page.request.post(runs, { headers: { ...csrf, ...key }, data })).status()).toBe(409)
  const multipart = { file: { name: 'qa.xml', buffer: await readFile(fixture), mimeType: 'application/xml' } }
  expect((await page.request.post(path + '/imports', { multipart })).status()).toBe(403)
  const upload = await request.post(path + '/imports', { headers: { ...headers, 'Idempotency-Key': randomUUID() }, multipart })
  expect(upload.status()).toBe(202)
  const importPath = upload.headers().location
  await expect.poll(async () => (await (await request.get(importPath, { headers })).json()).status,
    { timeout: 20000 }).toBe('COMPLETED')
  const close = await request.post(path + '/close', { headers })
  expect(close.status()).toBe(200)
  const report = await (await request.get(path + '/quality-gate', { headers: readOnly })).json()
  expect(report).toMatchObject({ decision: 'FAILED', phase: 'FINAL', summary: { passed: 1, failed: 1 } })
  await page.goto(path.replace('/api/v1/test-runs', '/runs'))
  await expect(page.getByRole('region', { name: 'Parecer de qualidade' })).toContainText('50%')
})

test('um conflito de política conserva o rascunho e permite adotar a revisão mais recente', async ({ page }) => {
  const headers = await login(page, 'admin')
  const current = await page.request.get(policy)
  const { minPassPercent, maxBlocked, maxRegressions, requireBaseline } = await current.json()
  const original = { minPassPercent, maxBlocked, maxRegressions, requireBaseline }
  await page.goto('/policy')
  const field = page.getByLabel('Aprovação mínima (%)')
  await field.fill('93')
  const changed = await page.request.put(policy, {
    headers: { ...headers, 'If-Match': current.headers().etag }, data: { ...original, maxBlocked: maxBlocked === 0 ? 1 : 0 },
  })
  expect(changed.status()).toBe(200)
  try {
    await page.context().clearCookies()
    await page.evaluate(() => window.dispatchEvent(new Event('lab:check-session')))
    await restore(page, 'admin')
    await expect(field).toHaveValue('93')
    await page.getByRole('button', { name: 'Aplicar às próximas rodadas' }).click()
    await page.getByRole('dialog').getByRole('button', { name: 'Aplicar às próximas rodadas' }).click()
    await expect(page.getByRole('alert')).toContainText('Outra revisão')
    await expect(field).toHaveValue('93')
    await page.getByRole('button', { name: 'Usar revisão atual' }).click()
    await expect(field).toHaveValue(String(minPassPercent))
  } finally {
    const renewed = (await page.request.get(session)).headers()['x-csrf-token']
    expect((await page.request.put(policy, { headers: { 'X-CSRF-Token': renewed, 'If-Match': changed.headers().etag },
      data: original })).ok()).toBe(true)
  }
})

test('reautentica sem enviar rascunhos e descarta dados quando a conta muda', async ({ page }) => {
  await login(page, 'tester')
  await page.goto('/runs/new')
  const field = page.getByLabel('Versão', { exact: true })
  await field.fill('rascunho-local')
  let writes = 0
  page.on('request', r => { if (r.method() === 'POST' && r.url().endsWith(runs)) writes++ })
  for (const role of ['tester', 'admin'] as const) {
    await page.context().clearCookies()
    await page.evaluate(() => window.dispatchEvent(new Event('lab:check-session')))
    await restore(page, role)
    await expect(field).toBeVisible()
    await expect(field).toHaveValue(role === 'tester' ? 'rascunho-local' : '')
    expect(writes).toBe(0)
  }
})

async function restore(page: Page, role: keyof typeof permissions) {
  await expect(page.getByText('Sessão expirada')).toBeVisible()
  const popup = page.waitForEvent('popup')
  await page.getByRole('button', { name: 'Entrar com a conta da equipe' }).click()
  const loginPage = await popup
  await loginPage.locator('#username').waitFor()
  expect(new URL(loginPage.url()).origin).toBe(provider)
  await loginPage.locator('#username').fill(role)
  await loginPage.locator('#password').fill(process.env['RL_' + role.toUpperCase() + '_PASSWORD']!)
  await loginPage.locator('#kc-login').click()
}

test('mantém a edição e o XML após perda da sessão sem reenviar até a confirmação', async ({ page }) => {
  const headers = await login(page, 'tester')
  const created = await page.request.post(runs, {
    headers: { ...headers, 'Idempotency-Key': randomUUID() }, data: { version: 'resume-' + randomUUID(), caseIds },
  })
  expect(created.status()).toBe(201)
  const id = (await created.json()).id
  const writes: number[] = []
  page.on('response', response => {
    const path = new URL(response.url()).pathname
    if (response.request().method() === 'PUT' && path === '/api/v1/test-cases/' + caseIds[0]
        || response.request().method() === 'POST' && path === runs + '/' + id + '/imports') {
      writes.push(response.status())
    }
  })
  await page.goto('/test-cases/' + caseIds[0] + '/edit')
  const title = page.getByLabel('Título', { exact: true })
  await title.fill('Rascunho privado')
  await page.context().clearCookies()
  await page.getByRole('button', { name: 'Salvar caso' }).click()
  await restore(page, 'tester')
  await expect(title).toHaveValue('Rascunho privado')
  expect(writes).toEqual([401])
  await page.context().clearCookies()
  await page.evaluate(() => window.dispatchEvent(new Event('lab:check-session')))
  await restore(page, 'admin')
  await expect(title).toBeVisible()
  await expect(title).not.toHaveValue('Rascunho privado')

  await page.goto('/runs/' + id + '/imports/new')
  const file = page.getByLabel('Arquivo JUnit XML')
  const submit = page.getByRole('button', { name: 'Importar resultados' })
  await file.setInputFiles({ name: 'resume.xml', mimeType: 'application/xml', buffer: await readFile(fixture) })
  await page.context().clearCookies()
  await submit.click()
  await restore(page, 'admin')
  await expect(page.getByText('resume.xml', { exact: true })).toBeVisible()
  expect(writes).toEqual([401, 401])
  await page.context().clearCookies()
  await page.evaluate(() => window.dispatchEvent(new Event('lab:check-session')))
  await restore(page, 'tester')
  await expect(file).toBeVisible()
  await expect(file).toHaveValue('')
  await expect(page.getByText('resume.xml', { exact: true })).toHaveCount(0)
  await file.setInputFiles({ name: 'confirmed.xml', mimeType: 'application/xml', buffer: await readFile(fixture) })
  await submit.click()
  await expect.poll(() => writes).toEqual([401, 401, 202])
  await expect.poll(async () => {
    const list = await page.request.get(runs + '/' + id + '/imports')
    return (await list.json()).items.map((item: { status: string }) => item.status)
  }, { timeout: 20000 }).toEqual(['COMPLETED'])
})
