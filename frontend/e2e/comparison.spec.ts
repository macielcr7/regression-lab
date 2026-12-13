import { expect, test } from '@playwright/test'
import type { APIRequestContext } from '@playwright/test'
import { randomUUID } from 'node:crypto'
import type { TestRun } from '../src/features/test-runs/testRunsApi'

async function openRun(request: APIRequestContext, version: string, caseId: string, status: 'PASSED' | 'FAILED') {
  const response = await request.post('/api/v1/test-runs', {
    headers: { 'Idempotency-Key': randomUUID() }, data: { version, caseIds: [caseId] },
  })
  expect(response.status()).toBe(201)
  const run = await response.json() as TestRun
  const item = run.items[0]
  const saved = await request.put('/api/v1/test-runs/' + run.id + '/items/' + item.id + '/result', {
    headers: { 'Idempotency-Key': randomUUID(), 'If-Match': item.resultEtag },
    data: { status, note: status === 'FAILED' ? 'Cupom não foi aplicado.' : null, defectUrl: null },
  })
  expect(saved.ok()).toBe(true)
  return run
}

test('compara a versão buscada com outra rodada e volta do histórico com o filtro preservado', async ({ page, request }) => {
  const id = randomUUID()
  const title = 'Validar cupom ' + id
  const created = await request.post('/api/v1/test-cases', {
    headers: { 'Idempotency-Key': randomUUID() },
    data: { title, steps: ['Aplicar cupom.'], expectedResult: 'Desconto concedido.' },
  })
  expect(created.status()).toBe(201)
  const { id: caseId } = await created.json()
  const baseline = await openRun(request, 'rc-base-' + id, caseId, 'PASSED')
  const current = await openRun(request, 'rc-atual-' + id, caseId, 'FAILED')

  await page.goto('/runs')
  await page.getByRole('searchbox', { name: 'Buscar por versão' }).fill(current.version.toUpperCase())
  const list = page.getByRole('region', { name: 'Lista de rodadas' })
  await expect(list.getByRole('link')).toHaveCount(1)
  await list.getByRole('link', { name: new RegExp(current.version) }).click()
  await page.getByRole('button', { name: 'Comparar', exact: true }).click()
  const dialog = page.getByRole('dialog')
  await dialog.getByRole('searchbox').fill(baseline.version)
  await dialog.getByRole('button', { name: new RegExp(baseline.version) }).click()
  await expect(page.getByRole('button', { name: /Regressões 1/ })).toBeVisible()
  await page.getByRole('button', { name: /Regressões 1/ }).click()
  await expect(page).toHaveURL(/change=REGRESSION/)
  const filtered = page.url()
  await page.reload()
  await expect(page.getByLabel('Filtrar por mudança')).toHaveValue('REGRESSION')
  await expect(page.getByText('Cupom não foi aplicado.')).toBeVisible()
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
  await page.getByRole('link', { name: /Atual.*Reprovado/ }).click()
  const item = page.locator('#item-' + current.items[0].id)
  await expect(item).toBeFocused()
  await expect(item.getByText('Tentativa 1')).toBeVisible()
  await page.getByRole('link', { name: 'Comparação' }).click()
  await expect(page).toHaveURL(filtered)
  await page.getByRole('link', { name: 'Inverter rodadas' }).click()
  await expect(page.getByRole('button', { name: /Recuperações 1/ })).toBeVisible()
  await expect(page.getByLabel('Filtrar por mudança')).toHaveValue('')
  await page.emulateMedia({ media: 'print' })
  await expect(page.getByText('Regression Lab · Comparação de rodadas')).toBeVisible()
  await expect(page.getByRole('button', { name: 'Imprimir relatório' })).toBeHidden()
})

test('distingue uma revisão das instruções de uma regressão no produto', async ({ page, request }) => {
  const title = 'Validar entrega ' + randomUUID()
  const definition = { title, steps: ['Selecionar frete padrão.'], expectedResult: 'Entrega em cinco dias.' }
  const created = await request.post('/api/v1/test-cases', {
    headers: { 'Idempotency-Key': randomUUID() }, data: definition,
  })
  expect(created.status()).toBe(201)
  const { id } = await created.json()
  const baseline = await openRun(request, 'release', id, 'PASSED')
  const edited = await request.put('/api/v1/test-cases/' + id, {
    headers: { 'If-Match': created.headers().etag },
    data: { ...definition, steps: ['Selecionar frete expresso.'], expectedResult: 'Entrega em um dia.' },
  })
  expect(edited.status()).toBe(200)
  const current = await openRun(request, 'release', id, 'FAILED')
  await page.goto('/compare?baseline=' + baseline.id + '&current=' + current.id)
  await expect(page.getByRole('button', { name: /Regressões 0/ })).toBeVisible()
  await page.getByLabel('Filtrar por mudança').selectOption('MODIFIED')
  await expect(page.getByText('Mudanças em passos e resultado esperado.')).toBeVisible()
  await expect(page.getByRole('link', { name: /Referência.*Aprovado/ })).toBeVisible()
  await expect(page.getByRole('link', { name: /Atual.*Reprovado/ })).toBeVisible()
})

test('alterna o tema e fecha o guia pelo teclado', async ({ page }) => {
  await page.goto('/runs')
  await page.getByRole('button', { name: 'Ativar tema escuro' }).click()
  await page.reload()
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'dark')
  const help = page.getByRole('button', { name: 'Guia rápido' })
  await help.click()
  await expect(page.getByRole('dialog', { name: 'Guia rápido' })).toBeVisible()
  await page.keyboard.press('Escape')
  await expect(page.getByRole('dialog')).toHaveCount(0)
  await expect(help).toBeFocused()
  await page.getByRole('button', { name: 'Ativar tema claro' }).click()
  await expect(page.locator('html')).toHaveAttribute('data-theme', 'light')
})
