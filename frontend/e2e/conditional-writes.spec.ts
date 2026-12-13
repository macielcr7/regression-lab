import { expect, test } from '@playwright/test'
import type { APIRequestContext } from '@playwright/test'
import { randomUUID } from 'node:crypto'

async function createCase(request: APIRequestContext) {
  const response = await request.post('/api/v1/test-cases', {
    headers: { 'Idempotency-Key': randomUUID() },
    data: { title: 'Caso concorrente ' + randomUUID(), steps: ['Abrir o carrinho.'], expectedResult: 'Carrinho aberto.' },
  })
  expect(response.status()).toBe(201)
  return await response.json() as { id: string; title: string }
}

test('mantém o rascunho de um caso desatualizado até a reaplicação explícita', async ({ context, page, request }) => {
  const data = await createCase(request)
  const other = await context.newPage()
  const editUrl = '/test-cases/' + data.id + '/edit'
  const draft = data.title + ' com ajuste local'
  const saved = data.title + ' com ajuste remoto'

  await Promise.all([page.goto(editUrl), other.goto(editUrl)])
  await page.getByLabel('Título', { exact: true }).fill(draft)
  await other.getByLabel('Título', { exact: true }).fill(saved)
  await other.getByRole('button', { name: 'Salvar caso' }).click()
  await expect(other.getByRole('link', { name: new RegExp(saved) })).toBeVisible()

  await page.getByRole('button', { name: 'Salvar caso' }).click()
  await expect(page.getByRole('alert')).toContainText('Outra alteração foi salva.')
  await expect(page.getByLabel('Título', { exact: true })).toHaveValue(draft)
  await page.getByRole('button', { name: 'Consultar versão atual' }).click()
  await expect(page.getByRole('region', { name: 'Revisão do caso' })).toContainText(saved)
  await expect(page.getByLabel('Título', { exact: true })).toHaveValue(draft)
  await page.getByRole('button', { name: 'Reaplicar alteração' }).click()
  await expect(page.getByRole('link', { name: new RegExp(draft) })).toBeVisible()
  expect(await (await request.get('/api/v1/test-cases/' + data.id)).json()).toMatchObject({ title: draft })
})

test('revisa uma tentativa concorrente antes de salvar o resultado local', async ({ context, page, request }) => {
  const data = await createCase(request)
  const opened = await request.post('/api/v1/test-runs', {
    headers: { 'Idempotency-Key': randomUUID() },
    data: { version: 'v-concorrente-' + randomUUID(), caseIds: [data.id] },
  })
  expect(opened.status()).toBe(201)
  const { id } = await opened.json() as { id: string }
  const other = await context.newPage()
  await Promise.all([page.goto('/runs/' + id), other.goto('/runs/' + id)])

  await page.getByRole('button', { name: 'Registrar resultado de ' + data.title }).click()
  await page.getByLabel('Resultado', { exact: true }).selectOption('PASSED')
  await page.getByLabel(/Observação/).fill('Resultado mantido no rascunho.')

  await other.getByRole('button', { name: 'Registrar resultado de ' + data.title }).click()
  await other.getByLabel('Resultado', { exact: true }).selectOption('FAILED')
  await other.getByLabel(/Observação/).fill('Reprovação registrada primeiro.')
  await other.getByRole('button', { name: 'Salvar resultado' }).click()
  await expect(other.getByRole('button', { name: 'Histórico de tentativas (1)' })).toBeVisible()

  await page.getByRole('button', { name: 'Salvar resultado' }).click()
  await expect(page.getByRole('alert')).toContainText('Outra tentativa foi registrada.')
  await expect(page.getByLabel(/Observação/)).toHaveValue('Resultado mantido no rascunho.')
  await page.getByRole('button', { name: 'Consultar resultado atual' }).click()
  await expect(page.getByRole('region', { name: 'Revisão do resultado' })).toContainText('Reprovação registrada primeiro.')
  await expect(page.getByLabel('Resultado', { exact: true })).toHaveValue('PASSED')
  await page.getByRole('button', { name: 'Confirmar nova tentativa' }).click()
  await expect(page.getByRole('button', { name: 'Histórico de tentativas (2)' })).toBeVisible()
})
