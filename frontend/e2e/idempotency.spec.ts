import { expect, test } from '@playwright/test'
import { randomUUID } from 'node:crypto'

test('recupera a abertura confirmada após perder a primeira resposta', async ({ page, request }) => {
  const version = 'v-reenvio-' + randomUUID()
  const title = 'Caso para reenvio ' + randomUUID()
  const created = await request.post('/api/v1/test-cases', {
    headers: { 'Idempotency-Key': randomUUID() },
    data: { title, steps: ['Executar o teste.'], expectedResult: 'Resultado esperado.' },
  })
  expect(created.status()).toBe(201)
  const writes: { key: string; location: string; replayed?: string }[] = []
  await page.route('**/api/v1/test-runs', async (route) => {
    if (route.request().method() !== 'POST') return route.continue()

    const response = await route.fetch()
    expect(response.status()).toBe(201)
    writes.push({
      key: route.request().headers()['idempotency-key'],
      location: response.headers()['location'],
      replayed: response.headers()['idempotency-replayed'],
    })

    if (writes.length === 1) await route.abort('failed')
    else await route.fulfill({ response })
  })

  await page.goto('/runs/new')
  await page.getByLabel('Versão').fill(version)
  const selectedCase = page.getByRole('checkbox', { name: new RegExp(title) })
  await selectedCase.check()
  await page.getByRole('button', { name: 'Abrir rodada' }).click()
  await expect(page.getByRole('alert')).toContainText('Você pode reenviar os mesmos dados.')
  await expect(page.getByLabel('Versão')).toHaveValue(version)
  await expect(selectedCase).toBeChecked()

  await page.getByRole('button', { name: 'Abrir rodada' }).click()
  await expect(page.getByRole('heading', { name: 'Rodada ' + version })).toBeVisible()
  expect(writes).toHaveLength(2)
  expect(writes[0].key).toBeTruthy()
  expect(writes[0].location).toBeTruthy()
  expect(writes[0].replayed).toBe('false')
  expect(writes[1]).toEqual({ ...writes[0], replayed: 'true' })
  expect(new URL(page.url()).pathname).toBe(writes[0].location.replace('/api/v1/test-runs/', '/runs/'))
})
