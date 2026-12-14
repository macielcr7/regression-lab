import { expect, test } from '@playwright/test'
import { randomUUID } from 'node:crypto'
import type { TestRun } from '../src/features/test-runs/testRunsApi'

test('fixa a referência, explica a regressão e preserva a decisão na impressão', async ({ page, request }) => {
  const name = randomUUID()
  const title = 'Frete expresso ' + name
  const headers = () => ({ 'Idempotency-Key': randomUUID() })
  const cases = await request.post('/api/v1/test-cases', {
    headers: headers(), data: { title, steps: ['Calcular entrega'], expectedResult: 'Entrega em dois dias' },
  })
  expect(cases.status()).toBe(201)
  const caseId = (await cases.json()).id
  const path = '/api/v1/test-runs'
  const version = 'base-' + name
  const opened = await request.post(path, { headers: headers(), data: { version, caseIds: [caseId] } })
  const reference: TestRun = await opened.json()
  async function result(run: TestRun, status: string) {
    const item = run.items[0]
    const recorded = await request.put(path + '/' + run.id + '/items/' + item.id + '/result',
      { headers: { ...headers(), 'If-Match': item.resultEtag }, data: { status, note: 'Verificar prazo' } })
    expect(recorded.status()).toBe(200)
  }
  await result(reference, 'PASSED')
  expect((await request.post(path + '/' + reference.id + '/close')).ok()).toBe(true)
  await page.goto('/runs/new')
  await page.getByLabel('Versão', { exact: true }).fill('release-' + name)
  await page.getByRole('button', { name: 'Escolher referência' }).click()
  await page.getByRole('searchbox', { name: 'Buscar por versão' }).fill(version)
  await page.getByRole('button', { name: new RegExp(version) }).click()
  await page.getByRole('searchbox', { name: 'Buscar título ou automação' }).fill(title)
  await page.getByRole('checkbox', { name: new RegExp(name) }).check()
  await page.getByRole('button', { name: 'Abrir rodada' }).click()
  await expect(page.getByText('Prévia do parecer')).toBeVisible()
  const run: TestRun = await (await request.get('/api/v1/test-runs/' + page.url().split('/').at(-1))).json()
  await result(run, 'FAILED')
  await page.reload()
  await page.getByRole('button', { name: 'Encerrar rodada' }).click()
  await expect(page.getByText(/prévia indica reprovação/)).toBeVisible()
  await page.getByRole('button', { name: 'Confirmar encerramento' }).click()
  await expect(page.getByRole('region', { name: 'Parecer de qualidade' })).toContainText('Reprovado')
  await page.getByRole('link', { name: 'Ver regressões' }).click()
  await expect(page.getByLabel('Filtrar por mudança')).toHaveValue('REGRESSION')
  await expect(page.getByRole('region', { name: 'Parecer de qualidade' })).toContainText('revisão aplicada')
  await page.getByRole('button', { name: 'Ativar tema escuro' }).click()
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
  await page.emulateMedia({ media: 'print' })
  await expect(page.getByText('Parecer de qualidade', { exact: true })).toBeVisible()
  await expect(page.getByText('Ver regressões')).toBeHidden()
})
