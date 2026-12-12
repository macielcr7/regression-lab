import { expect, test } from '@playwright/test'
import { randomUUID } from 'node:crypto'

test('preserva a falha e o defeito depois de reexecutar e encerrar uma rodada', async ({ page, request }, testInfo) => {
  const suffix = testInfo.project.name + '-' + Date.now()
  const title = 'Caso de regressão ' + suffix
  const auxiliaryTitle = 'Caso auxiliar ' + suffix
  const version = 'v-qa-' + suffix
  const defect = 'https://example.com/defeitos/42'

  const auxiliary = await request.post('/api/v1/test-cases', {
    headers: { 'Idempotency-Key': randomUUID() },
    data: { title: auxiliaryTitle, steps: ['Executar o teste.'], expectedResult: 'Resultado esperado.' },
  })
  expect(auxiliary.status()).toBe(201)

  await page.goto('/test-cases')
  await page.getByRole('link', { name: 'Novo caso' }).click()
  await page.getByLabel('Título').fill(title)
  await page.getByLabel('Passo 1', { exact: true }).fill('Abra o carrinho.')
  await page.getByRole('button', { name: 'Adicionar passo' }).click()
  await page.getByLabel('Passo 2', { exact: true }).fill('Insira um cupom.')
  await page.getByRole('button', { name: 'Subir passo 2', exact: true }).click()
  await expect(page.getByLabel('Passo 1', { exact: true })).toHaveValue('Insira um cupom.')
  await page.getByLabel('Resultado esperado').fill('O desconto é aplicado.')
  await page.getByRole('button', { name: 'Salvar caso' }).click()
  await expect(page.getByRole('link', { name: new RegExp(title) })).toBeVisible()

  await page.getByRole('navigation', { name: 'Principal' }).getByRole('link', { name: 'Rodadas' }).click()
  await page.getByRole('link', { name: 'Nova rodada' }).click()
  await page.getByLabel('Versão').fill(version)
  await page.getByRole('button', { name: 'Abrir rodada' }).click()
  await expect(page.getByRole('alert')).toContainText('Selecione pelo menos um caso.')
  await page.getByRole('checkbox', { name: new RegExp(title) }).check()
  await page.getByRole('checkbox', { name: new RegExp(auxiliaryTitle) }).check()
  await page.getByRole('button', { name: 'Abrir rodada' }).click()
  await expect(page.getByRole('heading', { name: 'Rodada ' + version })).toBeVisible()
  await expect(page.getByRole('button', { name: 'Encerrar rodada' })).toBeDisabled()
  const runPath = new URL(page.url()).pathname.replace('/runs/', '/api/v1/test-runs/')

  await page.getByRole('button', { name: 'Registrar resultado de ' + title }).click()
  await page.getByLabel('Resultado', { exact: true }).selectOption('FAILED')
  await page.getByRole('button', { name: 'Salvar resultado' }).click()
  await expect(page.getByRole('alert')).toContainText('Preencha a observação')
  await page.getByLabel(/Observação/).fill('Desconto não aplicado.')
  const defectInput = page.getByLabel(/Referência de defeito/)
  await defectInput.fill('ftp://example.com/defeitos/42')
  await page.getByRole('button', { name: 'Salvar resultado' }).click()
  await expect(defectInput).toHaveAttribute('aria-invalid', 'true')
  await expect(defectInput).toHaveAccessibleDescription('Informe um endereço HTTP ou HTTPS válido.')
  await defectInput.fill(defect)
  await page.getByRole('button', { name: 'Salvar resultado' }).click()

  await page.getByRole('button', { name: 'Registrar nova tentativa de ' + title }).click()
  await page.getByLabel('Resultado', { exact: true }).selectOption('PASSED')
  await page.getByLabel(/Observação/).fill('Desconto aplicado na reexecução.')
  await page.getByRole('button', { name: 'Salvar resultado' }).click()
  const firstItem = page.getByRole('article').filter({ has: page.getByRole('heading', { name: '1. ' + title, exact: true }) })
  await expect(firstItem.getByRole('button', { name: 'Histórico de tentativas (2)' })).toBeVisible()

  await page.getByRole('button', { name: 'Registrar resultado de ' + auxiliaryTitle }).click()
  await page.getByLabel('Resultado', { exact: true }).selectOption('PASSED')
  await page.getByRole('button', { name: 'Salvar resultado' }).click()
  await page.getByRole('button', { name: 'Encerrar rodada' }).click()
  await page.getByRole('button', { name: 'Confirmar encerramento' }).click()
  await expect(page.getByText('Encerrada', { exact: true })).toBeVisible()

  await page.getByRole('navigation', { name: 'Principal' }).getByRole('link', { name: 'Casos de teste' }).click()
  await page.getByRole('link', { name: new RegExp(title) }).click()
  await page.getByLabel('Título').fill(title + ' revisado')
  await page.getByRole('button', { name: 'Salvar caso' }).click()
  await page.getByRole('link', { name: new RegExp(title + ' revisado') }).click()
  await page.getByRole('button', { name: 'Arquivar caso' }).click()
  await page.getByRole('button', { name: 'Confirmar arquivamento' }).click()
  await expect(page.getByRole('button', { name: 'Arquivados' })).toHaveAttribute('aria-pressed', 'true')
  await expect(page.getByRole('link', { name: new RegExp(title + ' revisado') })).toBeVisible()

  await page.getByRole('navigation', { name: 'Principal' }).getByRole('link', { name: 'Rodadas' }).click()
  await page.getByRole('button', { name: 'Encerradas', exact: true }).click()
  await page.getByRole('link', { name: new RegExp(version) }).click()
  await page.reload()
  await expect(page.getByRole('heading', { name: '1. ' + title, exact: true })).toBeVisible()
  await firstItem.getByRole('button', { name: 'Histórico de tentativas (2)' }).click()
  const attempts = firstItem.locator('.attempt-list > li')
  await expect(attempts).toHaveCount(2)
  await expect(attempts.nth(0)).toContainText('Tentativa 2')
  await expect(attempts.nth(0)).toContainText('Aprovado')
  await expect(attempts.nth(0)).toContainText('Desconto aplicado na reexecução.')
  await expect(attempts.nth(1)).toContainText('Tentativa 1')
  await expect(attempts.nth(1)).toContainText('Reprovado')
  await expect(attempts.nth(1)).toContainText('Desconto não aplicado.')
  await expect(attempts.nth(1).getByRole('link', { name: 'Abrir referência de defeito' })).toHaveAttribute('href', defect)
  await expect(page.getByRole('button', { name: 'Encerrar rodada' })).toHaveCount(0)
  const response = await request.get(runPath)
  expect(response.ok()).toBe(true)
  expect(await response.json()).toMatchObject({
    version, status: 'CLOSED', summary: { total: 2, pending: 0, passed: 2, failed: 0, blocked: 0 },
  })
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth)).toBe(true)
})

test('a navegação principal e o formulário podem ser alcançados por teclado', async ({ page, request }) => {
  const title = 'Caso de teclado ' + randomUUID()
  const created = await request.post('/api/v1/test-cases', {
    headers: { 'Idempotency-Key': randomUUID() },
    data: { title, steps: ['Executar o teste.'], expectedResult: 'Resultado esperado.' },
  })
  expect(created.status()).toBe(201)
  await page.goto('/runs/new')
  await page.keyboard.press('Tab')
  await expect(page.getByRole('link', { name: 'Ir para o conteúdo' })).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(page.getByRole('main')).toBeFocused()
  const firstCheckbox = page.getByRole('checkbox').first()
  await expect(firstCheckbox).toBeVisible()
  await page.getByLabel('Versão').focus()
  await page.keyboard.type('v-teclado')
  await page.keyboard.press('Tab')
  const checkbox = page.getByRole('checkbox', { name: new RegExp(title) })
  await expect(firstCheckbox).toBeFocused()
  await page.keyboard.press('Space')
  await expect(firstCheckbox).toBeChecked()
  await expect(checkbox).toBeVisible()
})
