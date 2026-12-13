import { expect, test } from '@playwright/test'
import { randomUUID } from 'node:crypto'

test('preserva a referência atual ao reaplicar um rascunho e permite removê-la', async ({ page, request }, testInfo) => {
  const title = 'Referência ' + testInfo.project.name + '-' + randomUUID()
  const original = { title, steps: ['Executar o teste.'], expectedResult: 'Resultado esperado.',
    automationRef: { className: 'CheckoutTest', testName: 'appliesValidCoupon' } }
  const created = await request.post('/api/v1/test-cases', { headers: { 'Idempotency-Key': randomUUID() }, data: original })
  expect(created.status()).toBe(201)
  const { id } = await created.json() as { id: string }
  const latestRef = { className: 'CheckoutAtualizado', testName: 'appliesNewCoupon' }
  const writes: Record<string, unknown>[] = []
  await page.route('**/api/v1/test-cases/' + id, async (route) => {
    if (route.request().method() === 'PUT') writes.push(route.request().postDataJSON() as Record<string, unknown>)
    await route.continue()
  })
  await page.goto('/test-cases/' + id + '/edit')
  await expect(page.getByLabel('Classe')).toHaveValue('CheckoutTest')
  await expect(page.getByLabel('Nome do teste')).toHaveValue('appliesValidCoupon')
  await page.getByLabel('Título', { exact: true }).fill(title + ' alterado')
  const concurrent = await request.put('/api/v1/test-cases/' + id, {
    headers: { 'If-Match': created.headers().etag }, data: { ...original, automationRef: latestRef },
  })
  expect(concurrent.status()).toBe(200)
  await page.getByRole('button', { name: 'Salvar caso' }).click()
  await page.getByRole('button', { name: 'Consultar versão atual' }).click()
  await expect(page.getByText('Referência da automação: CheckoutAtualizado / appliesNewCoupon')).toBeVisible()
  await page.getByRole('button', { name: 'Reaplicar alteração' }).click()
  await expect(page).toHaveURL(/\/test-cases$/)
  expect(writes).toHaveLength(2)
  expect(writes[0]).not.toHaveProperty('automationRef')
  expect(writes[1]).not.toHaveProperty('automationRef')
  const afterConflict = await request.get('/api/v1/test-cases/' + id)
  expect((await afterConflict.json()).automationRef).toEqual(latestRef)

  await page.goto('/test-cases/' + id + '/edit')
  await page.getByLabel('Classe').clear()
  await page.getByRole('button', { name: 'Salvar caso' }).click()
  await expect(page.getByLabel('Classe')).toHaveAttribute('aria-invalid', 'true')
  await page.getByLabel('Nome do teste').clear()
  await page.getByRole('button', { name: 'Salvar caso' }).click()
  await expect(page).toHaveURL(/\/test-cases$/)
  expect(writes[2].automationRef).toBeNull()
  const removed = await request.get('/api/v1/test-cases/' + id)
  expect((await removed.json()).automationRef).toBeUndefined()
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
})
